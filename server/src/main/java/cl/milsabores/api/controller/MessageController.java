package cl.milsabores.api.controller;
import cl.milsabores.api.dto.ApiDtos.MessageRequest;
import cl.milsabores.api.dto.ApiDtos.MessageResponse;
import cl.milsabores.api.service.MessageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController @RequestMapping("/api/messages") @Tag(name="Mensajes",description="CRUD de mensajes de contacto")
public class MessageController {
    private final MessageService service;
    public MessageController(MessageService service){this.service=service;}
    @GetMapping @Operation(summary="Lista mensajes de contacto",security=@SecurityRequirement(name="bearerAuth")) public List<MessageResponse> all(){return service.all();}
    @GetMapping("/{id}") @Operation(summary="Obtiene un mensaje",security=@SecurityRequirement(name="bearerAuth")) public MessageResponse get(@PathVariable long id){return service.get(id);}
    @PostMapping @ResponseStatus(HttpStatus.CREATED) @Operation(summary="Crea un mensaje de contacto",security={}) public MessageResponse create(@Valid @RequestBody MessageRequest request){return service.create(request);}
    @PutMapping("/{id}") @Operation(summary="Actualiza un mensaje",security=@SecurityRequirement(name="bearerAuth")) public MessageResponse update(@PathVariable long id,@Valid @RequestBody MessageRequest request){return service.update(id,request);}
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) @Operation(summary="Elimina un mensaje",security=@SecurityRequirement(name="bearerAuth")) public void delete(@PathVariable long id){service.delete(id);}
}
