package cl.milsabores.api.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;

@Entity
@Table(name = "users")
public class UserAccount {
    @Id
    @Column(length = 12)
    private String run;
    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;
    @Column(name = "last_name", nullable = false, length = 120)
    private String lastName;
    @Column(nullable = false, unique = true, length = 180)
    private String email;
    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;
    @Column(name = "birth_date", nullable = false)
    private LocalDate birthDate;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserRole role;
    @Column(nullable = false, length = 120)
    private String region;
    @Column(nullable = false, length = 100)
    private String commune;
    @Column(nullable = false, length = 250)
    private String address;
    @Column(name = "promo_code", nullable = false, length = 30)
    private String promoCode = "";
    @Column(name = "free_cake_year")
    private Integer freeCakeYear;

    protected UserAccount() {}
    public UserAccount(String run, String firstName, String lastName, String email, String passwordHash,
                       LocalDate birthDate, UserRole role, String region, String commune, String address, String promoCode) {
        this.run = run; this.firstName = firstName; this.lastName = lastName; this.email = email;
        this.passwordHash = passwordHash; this.birthDate = birthDate; this.role = role; this.region = region;
        this.commune = commune; this.address = address; this.promoCode = promoCode == null ? "" : promoCode;
    }
    public String getRun() { return run; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public LocalDate getBirthDate() { return birthDate; }
    public UserRole getRole() { return role; }
    public String getRegion() { return region; }
    public String getCommune() { return commune; }
    public String getAddress() { return address; }
    public String getPromoCode() { return promoCode; }
    public Integer getFreeCakeYear() { return freeCakeYear; }
    public void update(String firstName, String lastName, String email, String passwordHash, LocalDate birthDate,
                       UserRole role, String region, String commune, String address, String promoCode) {
        this.firstName = firstName; this.lastName = lastName; this.email = email;
        if (passwordHash != null) this.passwordHash = passwordHash;
        this.birthDate = birthDate; this.role = role; this.region = region; this.commune = commune;
        this.address = address; this.promoCode = promoCode == null ? "" : promoCode;
    }
    public void markFreeCakeUsed(int year) { this.freeCakeYear = year; }
}
