package cl.milsabores.api.repository;
import cl.milsabores.api.model.Product;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
public interface ProductRepository extends JpaRepository<Product, String> {
    boolean existsByCategory_Id(String categoryId);
    List<Product> findAllByOrderByNameAsc();
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p join fetch p.category where p.code in :codes order by p.code")
    List<Product> lockAllByCodes(@Param("codes") Collection<String> codes);
    @Query("select p from Product p join fetch p.category where p.code = :code")
    Optional<Product> findWithCategory(@Param("code") String code);
}
