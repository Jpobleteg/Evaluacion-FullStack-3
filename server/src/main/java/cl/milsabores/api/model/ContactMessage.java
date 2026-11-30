package cl.milsabores.api.model;
import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity @Table(name="contact_messages")
public class ContactMessage {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(nullable=false, length=120) private String name;
    @Column(nullable=false, length=180) private String email;
    @Column(nullable=false, length=160) private String subject;
    @Column(nullable=false, length=3000) private String message;
    @Column(name="created_at", nullable=false) private OffsetDateTime createdAt=OffsetDateTime.now();
    protected ContactMessage() {}
    public ContactMessage(String name,String email,String subject,String message){this.name=name;this.email=email;this.subject=subject;this.message=message;}
    public void update(String name,String email,String subject,String message){this.name=name;this.email=email;this.subject=subject;this.message=message;}
    public Long getId(){return id;} public String getName(){return name;} public String getEmail(){return email;}
    public String getSubject(){return subject;} public String getMessage(){return message;} public OffsetDateTime getCreatedAt(){return createdAt;}
}
