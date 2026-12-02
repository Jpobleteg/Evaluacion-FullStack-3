package cl.milsabores.api.dto;

import cl.milsabores.api.model.OrderStatus;
import cl.milsabores.api.model.UserRole;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

public final class ApiDtos {
    private ApiDtos() {}

    public record CategoryRequest(@NotBlank @Size(max=100) String name, @Size(max=1000) String description) {}
    public record CategoryResponse(String id, String name, String description) {}

    public record ProductRequest(
        @NotBlank @Size(max=20) String code, @NotBlank String categoryId,
        @NotBlank @Size(max=160) String name, @Size(max=2500) String description,
        @NotNull @PositiveOrZero Integer price, @PositiveOrZero Integer offerPrice,
        @NotNull @PositiveOrZero Integer stock, @NotNull @PositiveOrZero Integer criticalStock,
        @NotNull Boolean customizable, @Size(max=1400000) String image) {}
    public record ProductResponse(String code, String categoryId, String category, String name,
        String description, Integer price, Integer offerPrice, Integer stock, Integer criticalStock,
        boolean customizable, String image) {}

    public record UserRequest(
        @NotBlank @Size(max=12) String run, @NotBlank @Size(max=100) String firstName,
        @NotBlank @Size(max=120) String lastName, @NotBlank @Email @Size(max=180) String email,
        @Size(min=4, max=100) String password, LocalDate birthDate, @NotNull UserRole role,
        @NotBlank @Size(max=120) String region, @NotBlank @Size(max=100) String commune,
        @NotBlank @Size(max=250) String address, @Size(max=30) String promoCode) {}
    public record UserResponse(String run, String firstName, String lastName, String email, LocalDate birthDate,
        UserRole role, String region, String commune, String address, String promoCode, Integer freeCakeYear) {}
    public record ProfileUpdateRequest(@NotBlank @Size(max=100) String firstName,
        @NotBlank @Size(max=120) String lastName, LocalDate birthDate, @NotBlank @Size(max=120) String region,
        @NotBlank @Size(max=100) String commune, @NotBlank @Size(max=250) String address,
        @Size(max=30) String promoCode, String currentPassword, @Size(min=4, max=100) String newPassword) {}

    public record LoginRequest(@NotBlank @Email String email, @NotBlank @Size(max=100) String password) {}
    public record RegisterRequest(
        @NotBlank @Size(max=12) String run, @NotBlank @Size(max=100) String firstName,
        @NotBlank @Size(max=120) String lastName, @NotBlank @Email @Size(max=180) String email,
        @NotBlank @Size(min=4, max=100) String password, LocalDate birthDate,
        @NotBlank @Size(max=120) String region, @NotBlank @Size(max=100) String commune,
        @NotBlank @Size(max=250) String address, @Size(max=30) String promoCode) {}
    public record AuthenticatedUser(String run, String firstName, String lastName, String email,
        LocalDate birthDate, UserRole role, String region, String commune, String address,
        String promoCode, Integer freeCakeYear) {}
    public record AuthResponse(String accessToken, String tokenType, long expiresIn,
        AuthenticatedUser user) {}

    public record OrderLineRequest(@NotBlank String code, @NotNull @Min(1) @Max(10) Integer quantity,
        @Pattern(regexp="S|M|L") String size, @Size(max=50) String message) {}
    public record CustomerRequest(@NotBlank String name, String surname, @Email String email) {}
    public record DeliveryRequest(@NotNull LocalDate date, @NotBlank String address, @NotBlank String region,
        @NotBlank String commune, String instructions) {}
    public record OrderRequest(List<@Valid OrderLineRequest> items, String userRun, @Valid CustomerRequest customer,
        @NotNull @Valid DeliveryRequest delivery, String coupon, @NotBlank String cardNumber) {}
    public record OrderLineResponse(String code, String name, String category, Integer quantity,
        Integer unitPrice, String size, String message) {}
    public record OrderResponse(String number, OffsetDateTime createdAt, String customerName, String customerEmail,
        LocalDate deliveryDate, String deliveryAddress, String deliveryRegion, String deliveryCommune,
        String deliveryInstructions, Integer subtotal, Integer discount, Integer total, OrderStatus status,
        List<OrderLineResponse> items) {}
    public record OrderStatusRequest(@NotNull OrderStatus status) {}

    public record MessageRequest(@NotBlank @Size(max=120) String name, @Email @Size(max=180) String email,
        @NotBlank @Size(max=160) String subject, @NotBlank @Size(max=3000) String message) {}
    public record MessageResponse(Long id, String name, String email, String subject, String message, OffsetDateTime createdAt) {}
    public record ErrorResponse(String error) {}
}
