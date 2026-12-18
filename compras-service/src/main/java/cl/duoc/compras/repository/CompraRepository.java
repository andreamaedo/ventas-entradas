package cl.duoc.compras.repository;

import cl.duoc.compras.model.Compra;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CompraRepository extends JpaRepository<Compra, Long> {
    boolean existsByCodigo(String codigo);
    Optional<Compra> findByCodigo(String codigo);
    List<Compra> findAllByOrderByIdDesc();
}
