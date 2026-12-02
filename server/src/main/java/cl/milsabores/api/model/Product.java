package cl.milsabores.api.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "products")
public class Product {
    @Id
    @Column(length = 20)
    private String code;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;
    @Column(nullable = false, length = 160)
    private String name;
    @Column(nullable = false, length = 2500)
    private String description = "";
    @Column(nullable = false)
    private Integer price;
    @Column(name = "offer_price")
    private Integer offerPrice;
    @Column(nullable = false)
    private Integer stock;
    @Column(name = "critical_stock", nullable = false)
    private Integer criticalStock;
    @Column(nullable = false)
    private boolean customizable;
    @Column(nullable = false, columnDefinition = "text")
    private String image = "";

    protected Product() {}
    public Product(String code, Category category, String name, String description, Integer price, Integer offerPrice,
                   Integer stock, Integer criticalStock, boolean customizable, String image) {
        this.code = code; this.category = category; this.name = name; this.description = description == null ? "" : description;
        this.price = price; this.offerPrice = offerPrice; this.stock = stock; this.criticalStock = criticalStock;
        this.customizable = customizable; this.image = image == null ? "" : image;
    }
    public String getCode() { return code; }
    public Category getCategory() { return category; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public Integer getPrice() { return price; }
    public Integer getOfferPrice() { return offerPrice; }
    public Integer getStock() { return stock; }
    public Integer getCriticalStock() { return criticalStock; }
    public boolean isCustomizable() { return customizable; }
    public String getImage() { return image; }
    public void update(Category category, String name, String description, Integer price, Integer offerPrice,
                       Integer stock, Integer criticalStock, boolean customizable, String image) {
        this.category = category; this.name = name; this.description = description == null ? "" : description;
        this.price = price; this.offerPrice = offerPrice; this.stock = stock; this.criticalStock = criticalStock;
        this.customizable = customizable; this.image = image == null ? "" : image;
    }
    public void reduceStock(int quantity) { this.stock -= quantity; }
    public void restoreStock(int quantity) { this.stock += quantity; }
}
