package demo2.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import demo2.model.article;
import demo2.model.order;

class OrderRepositoryTest {

    @TempDir
    Path dir;

    private Path file;
    private OrderRepository repo;

    @BeforeEach
    void setUp() {
        file = dir.resolve("orders.json");
        repo = new OrderRepository(file);
    }

    private static order sampleOrder(String id) {
        return new order(id, List.of(new article("Cable", 2, 5.0, 10.0)));
    }

    /** Simula volver a ejecutar la aplicación: un repositorio nuevo sobre el mismo fichero. */
    private OrderRepository reload() {
        return new OrderRepository(file);
    }

    @Test
    void createsFileFromSeedWhenMissing() {
        assertTrue(Files.exists(file));
        assertEquals(7, repo.findAll().size());
        assertTrue(repo.findById("O001").isPresent());
    }

    @Test
    void findByIdIgnoresCaseAndSpaces() {
        assertEquals("O002", repo.findById(" o002 ").orElseThrow().getId());
        assertTrue(repo.findById("NOPE").isEmpty());
        assertTrue(repo.findById("").isEmpty());
    }

    @Test
    void addPersistsNewOrder() {
        repo.add(sampleOrder("O100"));

        OrderRepository again = reload();
        assertEquals(8, again.findAll().size());
        order saved = again.findById("O100").orElseThrow();
        assertEquals("Cable", saved.getArticulos().get(0).getNombre());
        assertEquals(2, saved.getArticulos().get(0).getCantidad());
        assertEquals(5.0, saved.getArticulos().get(0).getPrecio());
        assertEquals(10.0, saved.getArticulos().get(0).getDescuento());
    }

    @Test
    void addTrimsId() {
        repo.add(sampleOrder("  O101  "));
        assertEquals("O101", reload().findById("O101").orElseThrow().getId());
    }

    @Test
    void addRejectsDuplicateId() {
        assertThrows(IllegalArgumentException.class, () -> repo.add(sampleOrder("O001")));
        assertThrows(IllegalArgumentException.class, () -> repo.add(sampleOrder("o001")));
        assertThrows(IllegalArgumentException.class, () -> repo.add(sampleOrder(" O001 ")));
        assertEquals(7, reload().findAll().size());
    }

    @Test
    void addRejectsInvalidOrders() {
        assertThrows(IllegalArgumentException.class, () -> repo.add(sampleOrder("  ")));
        assertThrows(IllegalArgumentException.class, () -> repo.add(new order("O200", List.of())));
        assertThrows(IllegalArgumentException.class,
                () -> repo.add(new order("O201", List.of(new article("", 1, 1.0, 0.0)))));
        assertThrows(IllegalArgumentException.class,
                () -> repo.add(new order("O202", List.of(new article("A", 0, 1.0, 0.0)))));
        assertThrows(IllegalArgumentException.class,
                () -> repo.add(new order("O203", List.of(new article("A", 1, -1.0, 0.0)))));
        assertThrows(IllegalArgumentException.class,
                () -> repo.add(new order("O204", List.of(new article("A", 1, 1.0, 101.0)))));
        assertEquals(7, repo.findAll().size());
    }

    @Test
    void deletePersists() {
        assertTrue(repo.delete("o007"));

        OrderRepository again = reload();
        assertEquals(6, again.findAll().size());
        assertTrue(again.findById("O007").isEmpty());
    }

    @Test
    void deleteUnknownIdReturnsFalse() {
        assertFalse(repo.delete("NOPE"));
        assertEquals(7, reload().findAll().size());
    }

    @Test
    void updateArticlesPersistsOnlyQuantityAndDiscount() {
        // O002: Monitor x1 @200 (5%), Headset x2 @40 (15%)
        repo.updateArticles("O002", List.of(3, 4), List.of(0.0, 50.0));

        order saved = reload().findById("O002").orElseThrow();
        article monitor = saved.getArticulos().get(0);
        article headset = saved.getArticulos().get(1);
        assertEquals("Monitor", monitor.getNombre());
        assertEquals(200.0, monitor.getPrecio());
        assertEquals(3, monitor.getCantidad());
        assertEquals(0.0, monitor.getDescuento());
        assertEquals("Headset", headset.getNombre());
        assertEquals(40.0, headset.getPrecio());
        assertEquals(4, headset.getCantidad());
        assertEquals(50.0, headset.getDescuento());
    }

    @Test
    void updateArticlesRejectsInvalidValues() {
        assertThrows(IllegalArgumentException.class,
                () -> repo.updateArticles("NOPE", List.of(1), List.of(0.0)));
        assertThrows(IllegalArgumentException.class,
                () -> repo.updateArticles("O002", List.of(1), List.of(0.0)));
        assertThrows(IllegalArgumentException.class,
                () -> repo.updateArticles("O002", List.of(0, 1), List.of(0.0, 0.0)));
        assertThrows(IllegalArgumentException.class,
                () -> repo.updateArticles("O002", List.of(1, 1), List.of(0.0, 100.5)));

        article monitor = reload().findById("O002").orElseThrow().getArticulos().get(0);
        assertEquals(1, monitor.getCantidad());
        assertEquals(5.0, monitor.getDescuento());
    }

    @Test
    void savedFileHasSameFormatAsSeed() throws Exception {
        repo.add(sampleOrder("O100"));
        String json = Files.readString(file);
        assertTrue(json.contains("\"id\""));
        assertTrue(json.contains("\"articles\""));
        assertTrue(json.contains("\"unitPrice\""));
        assertFalse(json.contains("grossTotal"));
        assertFalse(json.contains("discountedAmount"));
    }
}
