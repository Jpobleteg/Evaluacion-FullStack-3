package cl.milsabores.api.controller;
import cl.milsabores.api.dto.ApiDtos.OrderRequest;
import cl.milsabores.api.dto.ApiDtos.OrderResponse;
import cl.milsabores.api.dto.ApiDtos.OrderStatusRequest;
import cl.milsabores.api.model.UserRole;
import cl.milsabores.api.repository.UserRepository;
import cl.milsabores.api.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

@RestController @RequestMapping("/api/orders") @Tag(name="Órdenes",description="Compra, consulta, actualización de estado y eliminación de órdenes")
public class OrderController {
    private final OrderService service; private final UserRepository users;
    public OrderController(OrderService service,UserRepository users){this.service=service;this.users=users;}
    @GetMapping @Operation(summary="Lista órdenes; el cliente solo ve las propias")
    public List<OrderResponse> all(Authentication auth){
        if(hasStaffRole(auth))return service.all();
        return service.byCustomer(auth.getName());
    }
    @GetMapping("/{number}") @Operation(summary="Consulta una orden")
    public OrderResponse get(@PathVariable String number,Authentication auth){
        OrderResponse order=service.get(number);
        if(!hasStaffRole(auth)&&!order.customerEmail().equalsIgnoreCase(auth.getName()))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Solo puedes consultar tus propias órdenes.");
        return order;
    }
    @PostMapping @ResponseStatus(HttpStatus.CREATED) @Operation(summary="Crea una orden, calcula descuentos y reserva el stock")
    public OrderResponse create(@Valid @RequestBody OrderRequest request,Authentication auth){
        if(request.userRun()!=null&&!request.userRun().isBlank()){
            if(auth==null||auth.getName().equals("anonymousUser"))throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Inicia sesión para aplicar los beneficios de tu cuenta.");
            boolean staff=auth.getAuthorities().stream().anyMatch(a->a.getAuthority().equals("ROLE_ADMINISTRADOR")||a.getAuthority().equals("ROLE_VENDEDOR"));
            if(!staff){String ownRun=users.findByEmailIgnoreCase(auth.getName()).map(u->u.getRun()).orElse("");if(!ownRun.equalsIgnoreCase(request.userRun()))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"No puedes usar los beneficios de otra cuenta.");}
        }
        return service.create(request);
    }
    @PutMapping("/{number}") @Operation(summary="Actualiza el estado de una orden")
    public OrderResponse update(@PathVariable String number,@Valid @RequestBody OrderStatusRequest request){return service.updateStatus(number,request.status());}
    @DeleteMapping("/{number}") @ResponseStatus(HttpStatus.NO_CONTENT) @Operation(summary="Elimina una orden no entregada y devuelve sus productos al stock")
    public void delete(@PathVariable String number){service.delete(number);}
    private boolean hasStaffRole(Authentication auth){return auth.getAuthorities().stream().anyMatch(a->a.getAuthority().equals("ROLE_ADMINISTRADOR")||a.getAuthority().equals("ROLE_VENDEDOR"));}
}
