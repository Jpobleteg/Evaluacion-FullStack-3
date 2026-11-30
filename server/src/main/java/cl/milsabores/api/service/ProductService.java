package cl.milsabores.api.service;
import cl.milsabores.api.dto.ApiDtos.ProductRequest;
import cl.milsabores.api.dto.ApiDtos.ProductResponse;
import cl.milsabores.api.model.Category;
import cl.milsabores.api.model.Product;
import cl.milsabores.api.repository.CategoryRepository;
import cl.milsabores.api.repository.ProductRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

@Service
public class ProductService {
    private final ProductRepository products; private final CategoryRepository categories;
    public ProductService(ProductRepository products, CategoryRepository categories){this.products=products;this.categories=categories;}
    @Transactional(readOnly=true) public List<ProductResponse> all(){return products.findAllByOrderByNameAsc().stream().map(ProductService::toResponse).toList();}
    @Transactional(readOnly=true) public ProductResponse get(String code){return toResponse(products.findWithCategory(code).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"El producto no existe.")));}
    @Transactional public ProductResponse create(ProductRequest r){
        if(products.existsById(r.code()))throw new ResponseStatusException(HttpStatus.CONFLICT,"Ya existe un producto con ese código.");
        validateOffer(r); Category category=findCategory(r.categoryId());
        return toResponse(products.save(new Product(r.code().trim(),category,r.name().trim(),r.description(),r.price(),r.offerPrice(),r.stock(),r.criticalStock(),r.customizable(),r.image())));
    }
    @Transactional public ProductResponse update(String code,ProductRequest r){
        if(!code.equalsIgnoreCase(r.code()))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"El código del producto no puede cambiar.");
        validateOffer(r); Product p=products.findWithCategory(code).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"El producto no existe."));
        p.update(findCategory(r.categoryId()),r.name().trim(),r.description(),r.price(),r.offerPrice(),r.stock(),r.criticalStock(),r.customizable(),r.image());
        return toResponse(p);
    }
    @Transactional public void delete(String code){Product p=products.findById(code).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"El producto no existe."));products.delete(p);}
    private Category findCategory(String id){return categories.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.BAD_REQUEST,"La categoría seleccionada no existe."));}
    private void validateOffer(ProductRequest r){if(r.offerPrice()!=null&&r.offerPrice()>=r.price())throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"El precio de oferta debe ser menor que el precio normal.");}
    public static ProductResponse toResponse(Product p){return new ProductResponse(p.getCode(),p.getCategory().getId(),p.getCategory().getName(),p.getName(),p.getDescription(),p.getPrice(),p.getOfferPrice(),p.getStock(),p.getCriticalStock(),p.isCustomizable(),p.getImage());}
}
