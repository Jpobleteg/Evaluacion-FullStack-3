package cl.milsabores.api.controller;
import cl.milsabores.api.dto.ApiDtos.ProductRequest;
import cl.milsabores.api.dto.ApiDtos.ProductResponse;
import cl.milsabores.api.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController @RequestMapping("/api/products") @Tag(name="Productos",description="CRUD de productos e inventario")
public class ProductController {
    private final ProductService service;
    public ProductController(ProductService service){this.service=service;}
    @GetMapping @Operation(summary="Lista el catálogo de productos") public List<ProductResponse> all(){return service.all();}
    @GetMapping("/{code}") @Operation(summary="Obtiene un producto por código") public ProductResponse get(@PathVariable String code){return service.get(code);}
    @PostMapping @ResponseStatus(HttpStatus.CREATED) @Operation(summary="Crea un producto") public ProductResponse create(@Valid @RequestBody ProductRequest request){return service.create(request);}
    @PutMapping("/{code}") @Operation(summary="Actualiza un producto existente") public ProductResponse update(@PathVariable String code,@Valid @RequestBody ProductRequest request){return service.update(code,request);}
    @DeleteMapping("/{code}") @ResponseStatus(HttpStatus.NO_CONTENT) @Operation(summary="Elimina un producto que no esté en órdenes") public void delete(@PathVariable String code){service.delete(code);}
}
