package cl.milsabores.api.controller;
import cl.milsabores.api.repository.OrderRepository;
import cl.milsabores.api.repository.ProductRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.Map;

@RestController @Tag(name="Reportes",description="Indicadores de venta e inventario")
public class ReportController {
    private final OrderRepository orders; private final ProductRepository products;
    public ReportController(OrderRepository orders,ProductRepository products){this.orders=orders;this.products=products;}
    @GetMapping("/api/reports/summary") @Operation(summary="Consulta ventas, órdenes e inventario crítico")
    public Map<String,Object> summary(){
        long sales=orders.findAll().stream().mapToLong(o->o.getTotal()).sum();
        long critical=products.findAll().stream().filter(p->p.getStock()<=p.getCriticalStock()).count();
        return Map.of("ventasTotales",sales,"ordenesTotales",orders.count(),"productosCriticos",critical);
    }
}
