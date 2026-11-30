package cl.milsabores.api.model;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity @Table(name = "orders")
public class CustomerOrder {
    @Id private String number;
    @Column(name="created_at", nullable=false) private OffsetDateTime createdAt = OffsetDateTime.now();
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="user_run") private UserAccount user;
    @Column(name="customer_name", nullable=false, length=220) private String customerName;
    @Column(name="customer_email", nullable=false, length=180) private String customerEmail = "";
    @Column(name="delivery_date", nullable=false) private LocalDate deliveryDate;
    @Column(name="delivery_address", nullable=false, length=300) private String deliveryAddress;
    @Column(name="delivery_region", nullable=false, length=120) private String deliveryRegion;
    @Column(name="delivery_commune", nullable=false, length=100) private String deliveryCommune;
    @Column(name="delivery_instructions", nullable=false, length=500) private String deliveryInstructions = "";
    @Column(nullable=false) private Integer subtotal;
    @Column(nullable=false) private Integer discount;
    @Column(nullable=false) private Integer total;
    @Column(name="payment_authorization", nullable=false, length=30) private String paymentAuthorization;
    @Enumerated(EnumType.STRING) @Column(nullable=false, length=30) private OrderStatus status = OrderStatus.EN_PREPARACION;
    @OneToMany(mappedBy="order", cascade=CascadeType.ALL, orphanRemoval=true) @OrderBy("id ASC")
    private List<OrderItem> items = new ArrayList<>();

    protected CustomerOrder() {}
    public CustomerOrder(String number, UserAccount user, String customerName, String customerEmail, LocalDate deliveryDate,
        String deliveryAddress, String deliveryRegion, String deliveryCommune, String deliveryInstructions,
        int subtotal, int discount, int total, String paymentAuthorization) {
        this.number=number; this.user=user; this.customerName=customerName; this.customerEmail=customerEmail;
        this.deliveryDate=deliveryDate; this.deliveryAddress=deliveryAddress; this.deliveryRegion=deliveryRegion;
        this.deliveryCommune=deliveryCommune; this.deliveryInstructions=deliveryInstructions == null ? "" : deliveryInstructions;
        this.subtotal=subtotal; this.discount=discount; this.total=total; this.paymentAuthorization=paymentAuthorization;
    }
    public String getNumber(){return number;} public OffsetDateTime getCreatedAt(){return createdAt;}
    public UserAccount getUser(){return user;} public String getCustomerName(){return customerName;}
    public String getCustomerEmail(){return customerEmail;} public LocalDate getDeliveryDate(){return deliveryDate;}
    public String getDeliveryAddress(){return deliveryAddress;} public String getDeliveryRegion(){return deliveryRegion;}
    public String getDeliveryCommune(){return deliveryCommune;} public String getDeliveryInstructions(){return deliveryInstructions;}
    public Integer getSubtotal(){return subtotal;} public Integer getDiscount(){return discount;} public Integer getTotal(){return total;}
    public String getPaymentAuthorization(){return paymentAuthorization;} public OrderStatus getStatus(){return status;}
    public List<OrderItem> getItems(){return items;}
    public void addItem(OrderItem item){items.add(item); item.setOrder(this);}
    public void setStatus(OrderStatus status){this.status=status;}
}
