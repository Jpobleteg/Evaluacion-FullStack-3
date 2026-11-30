package cl.milsabores.api.model;
import jakarta.persistence.*;

@Entity @Table(name="order_items")
public class OrderItem {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="order_number", nullable=false) private CustomerOrder order;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="product_code", nullable=false) private Product product;
    @Column(name="product_name", nullable=false, length=160) private String productName;
    @Column(name="category_name", nullable=false, length=100) private String categoryName;
    @Column(nullable=false) private Integer quantity;
    @Column(name="unit_price", nullable=false) private Integer unitPrice;
    @Column(nullable=false, length=1) private String size;
    @Column(nullable=false, length=50) private String message;

    protected OrderItem() {}
    public OrderItem(Product product, int quantity, int unitPrice, String size, String message) {
        this.product=product; this.productName=product.getName(); this.categoryName=product.getCategory().getName();
        this.quantity=quantity; this.unitPrice=unitPrice; this.size=size; this.message=message == null ? "" : message;
    }
    public void setOrder(CustomerOrder order){this.order=order;}
    public Long getId(){return id;} public Product getProduct(){return product;} public String getProductName(){return productName;}
    public String getCategoryName(){return categoryName;} public Integer getQuantity(){return quantity;}
    public Integer getUnitPrice(){return unitPrice;} public String getSize(){return size;} public String getMessage(){return message;}
}
