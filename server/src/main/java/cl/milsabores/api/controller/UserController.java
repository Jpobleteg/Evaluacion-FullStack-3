package cl.milsabores.api.controller;
import cl.milsabores.api.dto.ApiDtos.UserRequest;
import cl.milsabores.api.dto.ApiDtos.UserResponse;
import cl.milsabores.api.dto.ApiDtos.ProfileUpdateRequest;
import cl.milsabores.api.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController @RequestMapping("/api/users") @Tag(name="Usuarios",description="Administración de usuarios y roles")
public class UserController {
    private final UserService service;
    public UserController(UserService service){this.service=service;}
    @GetMapping @Operation(summary="Lista usuarios (administrador)") public List<UserResponse> all(){return service.all();}
    @PutMapping("/me") @Operation(summary="Actualiza el perfil propio del usuario autenticado",security=@io.swagger.v3.oas.annotations.security.SecurityRequirement(name="bearerAuth"))
    public UserResponse updateMe(Authentication authentication,@Valid @RequestBody ProfileUpdateRequest request){return service.updateProfile(authentication.getName(),request);}
    @GetMapping("/{run}") @Operation(summary="Obtiene un usuario por RUN") public UserResponse get(@PathVariable String run){return service.get(run);}
    @PostMapping @ResponseStatus(HttpStatus.CREATED) @Operation(summary="Crea un usuario y guarda su contraseña cifrada") public UserResponse create(@Valid @RequestBody UserRequest request){return service.create(request);}
    @PutMapping("/{run}") @Operation(summary="Actualiza un usuario") public UserResponse update(@PathVariable String run,@Valid @RequestBody UserRequest request){return service.update(run,request);}
    @DeleteMapping("/{run}") @ResponseStatus(HttpStatus.NO_CONTENT) @Operation(summary="Elimina un usuario") public void delete(@PathVariable String run){service.delete(run);}
}
