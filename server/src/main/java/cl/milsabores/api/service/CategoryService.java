package cl.milsabores.api.service;
import cl.milsabores.api.dto.ApiDtos.CategoryRequest;
import cl.milsabores.api.dto.ApiDtos.CategoryResponse;
import cl.milsabores.api.model.Category;
import cl.milsabores.api.repository.CategoryRepository;
import cl.milsabores.api.repository.ProductRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.text.Normalizer;
import java.util.List;

@Service
public class CategoryService {
    private final CategoryRepository categories;
    private final ProductRepository products;
    public CategoryService(CategoryRepository categories, ProductRepository products) { this.categories=categories; this.products=products; }

    @Transactional(readOnly=true)
    public List<CategoryResponse> all() { return categories.findAll().stream().map(CategoryService::toResponse).toList(); }
    @Transactional(readOnly=true)
    public CategoryResponse get(String id) { return toResponse(find(id)); }
    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        String id=slug(request.name());
        if (categories.existsById(id) || categories.existsByNameIgnoreCase(request.name())) throw new ResponseStatusException(HttpStatus.CONFLICT,"Ya existe una categoría con ese nombre.");
        return toResponse(categories.save(new Category(id,request.name().trim(),request.description())));
    }
    @Transactional
    public CategoryResponse update(String id, CategoryRequest request) {
        Category category=find(id);
        if (categories.existsByNameIgnoreCase(request.name()) && !category.getName().equalsIgnoreCase(request.name())) throw new ResponseStatusException(HttpStatus.CONFLICT,"Ya existe una categoría con ese nombre.");
        category.setName(request.name().trim()); category.setDescription(request.description());
        return toResponse(category);
    }
    @Transactional
    public void delete(String id) {
        Category category=find(id);
        if(products.existsByCategory_Id(id)) throw new ResponseStatusException(HttpStatus.CONFLICT,"No se puede eliminar: la categoría todavía tiene productos.");
        categories.delete(category);
    }
    private Category find(String id) { return categories.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"La categoría no existe.")); }
    private static CategoryResponse toResponse(Category c) { return new CategoryResponse(c.getId(),c.getName(),c.getDescription()); }
    private static String slug(String value) { return Normalizer.normalize(value.trim().toLowerCase(),Normalizer.Form.NFD).replaceAll("\\p{M}","").replaceAll("[^a-z0-9]+","-").replaceAll("^-|-$",""); }
}
