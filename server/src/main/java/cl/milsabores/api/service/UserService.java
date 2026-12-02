package cl.milsabores.api.service;
import cl.milsabores.api.dto.ApiDtos.UserRequest;
import cl.milsabores.api.dto.ApiDtos.UserResponse;
import cl.milsabores.api.dto.ApiDtos.ProfileUpdateRequest;
import cl.milsabores.api.model.UserAccount;
import cl.milsabores.api.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

@Service
public class UserService {
    private final UserRepository users; private final PasswordEncoder encoder;
    public UserService(UserRepository users,PasswordEncoder encoder){this.users=users;this.encoder=encoder;}
    @Transactional(readOnly=true) public List<UserResponse> all(){return users.findAll().stream().map(UserService::toResponse).toList();}
    @Transactional(readOnly=true) public UserResponse get(String run){return toResponse(find(run));}
    @Transactional public UserResponse create(UserRequest r){
        if(users.existsById(r.run())||users.findByEmailIgnoreCase(r.email()).isPresent())throw new ResponseStatusException(HttpStatus.CONFLICT,"El RUN o correo ya está registrado.");
        if(r.password()==null||r.password().isBlank())throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"La contraseña es obligatoria.");
        return toResponse(users.save(new UserAccount(r.run().trim(),r.firstName().trim(),r.lastName().trim(),r.email().trim().toLowerCase(),encoder.encode(r.password()),r.birthDate(),r.role(),r.region(),r.commune(),r.address(),r.promoCode())));
    }
    @Transactional public UserResponse update(String run,UserRequest r){
        UserAccount u=find(run);
        if(!run.equalsIgnoreCase(r.run()))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"El RUN no puede cambiar.");
        users.findByEmailIgnoreCase(r.email()).filter(other->!other.getRun().equals(run)).ifPresent(other->{throw new ResponseStatusException(HttpStatus.CONFLICT,"El correo ya está registrado.");});
        u.update(r.firstName().trim(),r.lastName().trim(),r.email().trim().toLowerCase(),r.password()==null||r.password().isBlank()?null:encoder.encode(r.password()),r.birthDate(),r.role(),r.region(),r.commune(),r.address(),r.promoCode());
        return toResponse(u);
    }
    @Transactional public UserResponse updateProfile(String email,ProfileUpdateRequest r){
        UserAccount user=users.findByEmailIgnoreCase(email).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"El usuario no existe."));
        String passwordHash=null;
        if(r.newPassword()!=null&&!r.newPassword().isBlank()){
            if(r.currentPassword()==null||!encoder.matches(r.currentPassword(),user.getPasswordHash()))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"La contraseña actual no es correcta.");
            passwordHash=encoder.encode(r.newPassword());
        }
        user.update(r.firstName().trim(),r.lastName().trim(),user.getEmail(),passwordHash,r.birthDate(),user.getRole(),
            r.region().trim(),r.commune().trim(),r.address().trim(),r.promoCode()==null?user.getPromoCode():r.promoCode());
        return toResponse(user);
    }
    @Transactional public void delete(String run){users.delete(find(run));}
    private UserAccount find(String run){return users.findById(run).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"El usuario no existe."));}
    private static UserResponse toResponse(UserAccount u){return new UserResponse(u.getRun(),u.getFirstName(),u.getLastName(),u.getEmail(),u.getBirthDate(),u.getRole(),u.getRegion(),u.getCommune(),u.getAddress(),u.getPromoCode(),u.getFreeCakeYear());}
}
