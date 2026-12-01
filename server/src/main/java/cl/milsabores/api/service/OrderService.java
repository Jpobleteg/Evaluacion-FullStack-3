package cl.milsabores.api.service;

import cl.milsabores.api.dto.ApiDtos.*;
import cl.milsabores.api.model.*;
import cl.milsabores.api.repository.OrderRepository;
import cl.milsabores.api.repository.ProductRepository;
import cl.milsabores.api.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDate;
import java.time.Period;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class OrderService {
    private static final Map<String,Double> SIZE_FACTORS=Map.of("S",1.0,"M",1.5,"L",2.2);
    private static final Set<String> VALID_COUPONS=Set.of("FELICES50");
    private final OrderRepository orders; private final ProductRepository products; private final UserRepository users; private final EntityManager entityManager;
    public OrderService(OrderRepository orders,ProductRepository products,UserRepository users,EntityManager entityManager){this.orders=orders;this.products=products;this.users=users;this.entityManager=entityManager;}

    @Transactional(readOnly=true) public List<OrderResponse> all(){return orders.findAllByOrderByCreatedAtDesc().stream().map(OrderService::toResponse).toList();}
    @Transactional(readOnly=true) public List<OrderResponse> byCustomer(String email){return orders.findByCustomerEmailIgnoreCaseOrderByCreatedAtDesc(email).stream().map(OrderService::toResponse).toList();}
    @Transactional(readOnly=true) public OrderResponse get(String number){return toResponse(find(number));}

    @Transactional
    public OrderResponse create(OrderRequest request){
        if(request.items()==null||request.items().isEmpty())throw bad("Agrega al menos un producto al pedido.");
        validateDelivery(request.delivery().date());
        String card=request.cardNumber().replaceAll("\\s","");
        if(!card.matches("\\d{13,19}")||!luhn(card))throw bad("El número de tarjeta no es válido.");
        if(card.startsWith("4000"))throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,"El banco rechazó la transacción (fondos insuficientes).");
        if(request.coupon()!=null&&!request.coupon().isBlank()&&!VALID_COUPONS.contains(request.coupon().trim().toUpperCase()))throw bad("Cupón no válido. Prueba con FELICES50.");

        UserAccount user=null;
        if(request.userRun()!=null&&!request.userRun().isBlank())user=users.findById(request.userRun()).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"El usuario indicado no existe."));

        List<String> codes=request.items().stream().map(OrderLineRequest::code).distinct().sorted().toList();
        Map<String,Product> productMap=products.lockAllByCodes(codes).stream().collect(Collectors.toMap(Product::getCode,Function.identity()));
        if(productMap.size()!=codes.size())throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Uno o más productos ya no están disponibles.");
        Map<String,Integer> quantities=new HashMap<>();
        request.items().forEach(line->quantities.merge(line.code(),line.quantity(),Integer::sum));
        quantities.forEach((code,quantity)->{Product product=productMap.get(code);if(quantity>product.getStock())throw new ResponseStatusException(HttpStatus.CONFLICT,"Solo quedan "+product.getStock()+" unidades de "+product.getName()+".");});

        List<CalculatedLine> lines=request.items().stream().map(line->{
            Product product=productMap.get(line.code()); int price=product.getOfferPrice()!=null?product.getOfferPrice():product.getPrice();
            int unitPrice=(int)Math.round(price*SIZE_FACTORS.getOrDefault(line.size()==null?"S":line.size(),1.0));
            return new CalculatedLine(line,product,unitPrice,unitPrice*line.quantity());
        }).toList();
        int subtotal=lines.stream().mapToInt(CalculatedLine::subtotal).sum(); int year=LocalDate.now().getYear();
        int cakeDiscount=0; boolean birthdayUsed=false;
        if(user!=null&&isBirthdayBenefit(user,year)){
            Optional<CalculatedLine> freeCake=lines.stream().filter(line->isCake(line.product())).max(Comparator.comparingInt(CalculatedLine::unitPrice));
            if(freeCake.isPresent()){cakeDiscount=freeCake.get().unitPrice();birthdayUsed=true;}
        }
        int percentage=0;
        if(user!=null&&user.getBirthDate()!=null&&Period.between(user.getBirthDate(),LocalDate.now()).getYears()>=50)percentage=50;
        else if((user!=null&&"FELICES50".equalsIgnoreCase(user.getPromoCode()))||VALID_COUPONS.contains(request.coupon()==null?"":request.coupon().trim().toUpperCase()))percentage=10;
        int percentDiscount=(int)Math.round((subtotal-cakeDiscount)*percentage/100.0); int discount=cakeDiscount+percentDiscount;
        int total=Math.max(0,subtotal-discount);
        Object sequenceValue=entityManager.createNativeQuery("SELECT nextval('order_number_seq')").getSingleResult();
        String number="B"+String.format("%05d",((Number)sequenceValue).longValue());
        CustomerRequest customer=request.customer();
        String fullName=customer!=null?(customer.name()+" "+Objects.toString(customer.surname(),"")).trim():user!=null?(user.getFirstName()+" "+user.getLastName()).trim():"Invitado";
        String email=customer!=null&&customer.email()!=null?customer.email():user==null?"":user.getEmail();
        DeliveryRequest delivery=request.delivery();
        CustomerOrder order=new CustomerOrder(number,user,fullName,email,delivery.date(),delivery.address(),delivery.region(),delivery.commune(),delivery.instructions(),subtotal,discount,total,"AUT"+String.valueOf(System.currentTimeMillis()).substring(7));
        lines.forEach(line->order.addItem(new OrderItem(line.product(),line.request().quantity(),line.unitPrice(),line.request().size()==null?"S":line.request().size(),line.request().message())));
        orders.save(order);
        quantities.forEach((code,quantity)->productMap.get(code).reduceStock(quantity));
        if(birthdayUsed)user.markFreeCakeUsed(year);
        return toResponse(order);
    }

    @Transactional public OrderResponse updateStatus(String number,OrderStatus status){CustomerOrder order=find(number);order.setStatus(status);return toResponse(order);}
    @Transactional public void delete(String number){
        CustomerOrder order=find(number);
        if(order.getStatus()==OrderStatus.ENTREGADO)throw new ResponseStatusException(HttpStatus.CONFLICT,"No se puede eliminar una orden ya entregada.");
        order.getItems().forEach(item->item.getProduct().restoreStock(item.getQuantity()));
        orders.delete(order);
    }

    private CustomerOrder find(String number){return orders.findById(number).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"La orden no existe."));}
    private boolean isBirthdayBenefit(UserAccount user,int year){LocalDate birthday=user.getBirthDate();return birthday!=null&&user.getEmail().toLowerCase().endsWith("@duoc.cl")&&birthday.getMonth()==LocalDate.now().getMonth()&&birthday.getDayOfMonth()==LocalDate.now().getDayOfMonth()&&!Objects.equals(user.getFreeCakeYear(),year);}
    private boolean isCake(Product p){return p.getName().toLowerCase().matches(".*(torta|cheesecake).*")||p.getCategory().getName().startsWith("Tortas");}
    private void validateDelivery(LocalDate date){long days=ChronoUnit.DAYS.between(LocalDate.now(),date);if(days<2)throw bad("La entrega debe ser al menos en 2 días más.");if(days>60)throw bad("Solo aceptamos pedidos hasta 60 días en adelante.");if(date.getDayOfWeek().getValue()==7)throw bad("No hacemos entregas los domingos.");}
    private boolean luhn(String value){int sum=0;boolean doubleDigit=false;for(int i=value.length()-1;i>=0;i--){int digit=value.charAt(i)-'0';if(doubleDigit){digit*=2;if(digit>9)digit-=9;}sum+=digit;doubleDigit=!doubleDigit;}return sum%10==0;}
    private static ResponseStatusException bad(String message){return new ResponseStatusException(HttpStatus.BAD_REQUEST,message);}
    private static OrderResponse toResponse(CustomerOrder o){
        List<OrderLineResponse> lines=o.getItems().stream().map(i->new OrderLineResponse(i.getProduct().getCode(),i.getProductName(),i.getCategoryName(),i.getQuantity(),i.getUnitPrice(),i.getSize(),i.getMessage())).toList();
        return new OrderResponse(o.getNumber(),o.getCreatedAt(),o.getCustomerName(),o.getCustomerEmail(),o.getDeliveryDate(),o.getDeliveryAddress(),o.getDeliveryRegion(),o.getDeliveryCommune(),o.getDeliveryInstructions(),o.getSubtotal(),o.getDiscount(),o.getTotal(),o.getStatus(),lines);
    }
    private record CalculatedLine(OrderLineRequest request,Product product,int unitPrice,int subtotal) {}
}
