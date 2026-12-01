package cl.milsabores.api.config;
import cl.milsabores.api.model.*;
import cl.milsabores.api.repository.CategoryRepository;
import cl.milsabores.api.repository.ProductRepository;
import cl.milsabores.api.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
public class DataSeeder implements CommandLineRunner {
    private final CategoryRepository categories; private final ProductRepository products; private final UserRepository users; private final PasswordEncoder encoder;
    private final boolean demoUsersEnabled;
    public DataSeeder(CategoryRepository categories,ProductRepository products,UserRepository users,PasswordEncoder encoder,
                      @Value("${app.security.demo-users-enabled:false}") boolean demoUsersEnabled){
        this.categories=categories;this.products=products;this.users=users;this.encoder=encoder;this.demoUsersEnabled=demoUsersEnabled;
    }
    @Override public void run(String... args){
        List<CategorySeed> categoryData=List.of(
            new CategorySeed("tortas-cuadradas","Tortas Cuadradas","Tortas para celebraciones grandes."),
            new CategorySeed("tortas-circulares","Tortas Circulares","Nuestras tortas clásicas."),
            new CategorySeed("postres-individuales","Postres Individuales","Porciones individuales."),
            new CategorySeed("sin-azucar","Productos Sin Azúcar","Endulzados con fruta y stevia."),
            new CategorySeed("pasteleria-tradicional","Pastelería Tradicional","Recetas de las abuelas fundadoras."),
            new CategorySeed("sin-gluten","Productos Sin Gluten","Elaborados en zona separada."),
            new CategorySeed("veganos","Productos Vegana","Sin ingredientes de origen animal."),
            new CategorySeed("tortas-especiales","Tortas Especiales","Tortas diseñadas a pedido."));
        categoryData.forEach(c->categories.findById(c.id()).orElseGet(()->categories.save(new Category(c.id(),c.name(),c.description()))));
        Map<String,Category> byName=categories.findAll().stream().collect(Collectors.toMap(Category::getName,c->c));
        List<ProductSeed> productData=List.of(
            new ProductSeed("TC001","Tortas Cuadradas","Torta Cuadrada de Chocolate",45000,null,10,3,true),
            new ProductSeed("TC002","Tortas Cuadradas","Torta Cuadrada de Frutas",50000,42000,8,3,true),
            new ProductSeed("TT001","Tortas Circulares","Torta Circular de Vainilla",40000,null,12,3,true),
            new ProductSeed("TT002","Tortas Circulares","Torta Circular de Manjar",42000,null,9,3,true),
            new ProductSeed("PI001","Postres Individuales","Mousse de Chocolate",5000,null,30,5,false),
            new ProductSeed("PI002","Postres Individuales","Tiramisú Clásico",5500,4500,25,5,false),
            new ProductSeed("PSA001","Productos Sin Azúcar","Torta Sin Azúcar de Naranja",48000,null,6,2,true),
            new ProductSeed("PSA002","Productos Sin Azúcar","Cheesecake Sin Azúcar",47000,39900,5,2,false),
            new ProductSeed("PT001","Pastelería Tradicional","Empanada de Manzana",3000,null,40,8,false),
            new ProductSeed("PT002","Pastelería Tradicional","Tarta de Santiago",6000,4900,15,4,false),
            new ProductSeed("PG001","Productos Sin Gluten","Brownie Sin Gluten",4000,null,20,5,false),
            new ProductSeed("PG002","Productos Sin Gluten","Pan Sin Gluten",3500,null,18,5,false),
            new ProductSeed("PV001","Productos Vegana","Torta Vegana de Chocolate",50000,null,4,2,true),
            new ProductSeed("PV002","Productos Vegana","Galletas Veganas de Avena",4500,3500,35,6,false),
            new ProductSeed("TE001","Tortas Especiales","Torta Especial de Cumpleaños",55000,49000,7,2,true),
            new ProductSeed("TE002","Tortas Especiales","Torta Especial de Boda",60000,null,3,1,true));
        for(ProductSeed p:productData)if(!products.existsById(p.code()))products.save(new Product(p.code(),byName.get(p.category()),p.name(),"Producto artesanal de Pastelería Mil Sabores.",p.price(),p.offer(),p.stock(),p.critical(),p.customizable(),"img/productos/"+p.code()+".svg"));
        if(demoUsersEnabled){
            addUser("190110222","Ana","Torres Muñoz","admin@duoc.cl","admin123","1990-05-14",UserRole.ADMINISTRADOR,"Región Metropolitana de Santiago","Santiago","Av. Libertador Bernardo O'Higgins 1234","");
            addUser("112223339","Pedro","Soto Lagos","vendedor@duoc.cl","vende123","1985-10-02",UserRole.VENDEDOR,"Región Metropolitana de Santiago","Providencia","Av. Providencia 2020","");
            addUser("76543216","Rosa","Pérez Rojas","rosa@gmail.com","rosa1234","1965-03-21",UserRole.CLIENTE,"Región del Biobío","Concepción","Calle Barros Arana 45","FELICES50");
        }
    }
    private void addUser(String run,String first,String last,String email,String password,String birthday,UserRole role,String region,String commune,String address,String promo){
        if(!users.existsById(run))users.save(new UserAccount(run,first,last,email,encoder.encode(password),LocalDate.parse(birthday),role,region,commune,address,promo));
    }
    private record CategorySeed(String id,String name,String description){}
    private record ProductSeed(String code,String category,String name,int price,Integer offer,int stock,int critical,boolean customizable){}
}
