package cl.milsabores.api.repository;
import cl.milsabores.api.model.ContactMessage;
import org.springframework.data.jpa.repository.JpaRepository;
public interface MessageRepository extends JpaRepository<ContactMessage, Long> {}
