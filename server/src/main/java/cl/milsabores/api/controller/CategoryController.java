package cl.milsabores.api.controller;
import cl.milsabores.api.dto.ApiDtos.CategoryRequest;
import cl.milsabores.api.dto.ApiDtos.CategoryResponse;
import cl.milsabores.api.service.CategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController @RequestMapping("/api/categories") @Tag(name="Categorías",description="CRUD de categorías del catálogo")
public class CategoryController {
    private final CategoryService service;
    public CategoryController(CategoryService service){this.service=service;}
    @GetMapping @Operation(summary="Lista las categorías") public List<CategoryResponse> all(){return service.all();}
    @GetMapping("/{id}") @Operation(summary="Obtiene una categoría por su identificador") public CategoryResponse get(@PathVariable String id){return service.get(id);}
    @PostMapping @ResponseStatus(HttpStatus.CREATED) @Operation(summary="Crea una categoría") public CategoryResponse create(@Valid @RequestBody CategoryRequest request){return service.create(request);}
    @PutMapping("/{id}") @Operation(summary="Actualiza el nombre y descripción de una categoría") public CategoryResponse update(@PathVariable String id,@Valid @RequestBody CategoryRequest request){return service.update(id,request);}
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) @Operation(summary="Elimina una categoría sin productos asociados") public void delete(@PathVariable String id){service.delete(id);}
}
