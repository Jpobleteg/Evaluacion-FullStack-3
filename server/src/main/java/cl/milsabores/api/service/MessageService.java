package cl.milsabores.api.service;
import cl.milsabores.api.dto.ApiDtos.MessageRequest;
import cl.milsabores.api.dto.ApiDtos.MessageResponse;
import cl.milsabores.api.model.ContactMessage;
import cl.milsabores.api.repository.MessageRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

@Service
public class MessageService {
    private final MessageRepository messages;
    public MessageService(MessageRepository messages){this.messages=messages;}
    @Transactional(readOnly=true) public List<MessageResponse> all(){return messages.findAll().stream().map(MessageService::map).toList();}
    @Transactional(readOnly=true) public MessageResponse get(long id){return map(find(id));}
    @Transactional public MessageResponse create(MessageRequest r){return map(messages.save(new ContactMessage(r.name().trim(),email(r.email()),r.subject().trim(),r.message().trim())));}
    @Transactional public MessageResponse update(long id,MessageRequest r){ContactMessage m=find(id);m.update(r.name().trim(),email(r.email()),r.subject().trim(),r.message().trim());return map(m);}
    @Transactional public void delete(long id){messages.delete(find(id));}
    private ContactMessage find(long id){return messages.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"El mensaje no existe."));}
    private static String email(String value){return value==null?"":value.trim();}
    private static MessageResponse map(ContactMessage m){return new MessageResponse(m.getId(),m.getName(),m.getEmail(),m.getSubject(),m.getMessage(),m.getCreatedAt());}
}
