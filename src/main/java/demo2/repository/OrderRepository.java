package demo2.repository;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import demo2.model.article;
import demo2.model.order;

/**
 * "Base de datos" de pedidos: un fichero JSON con la lista completa.
 *
 * Al crear el repositorio se carga el fichero en memoria; si no existe, se crea antes copiando
 * los datos iniciales del recurso /orders.json. Cada alta, edición o baja actualiza la lista en
 * memoria y sobrescribe el fichero entero con ella.
 */
public class OrderRepository {

    /** Datos iniciales incluidos en la aplicación. */
    public static final String SEED_RESOURCE = "/orders.json";

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final Path file;
    private final List<order> orders;

    public OrderRepository(Path file) {
        this.file = file.toAbsolutePath();
        try {
            if (Files.notExists(this.file)) {
                createFromSeed();
            }
            this.orders = new ArrayList<>(
                    MAPPER.readValue(this.file.toFile(), new TypeReference<List<order>>() {}));
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo cargar " + this.file, e);
        }
    }

    public Path getFile() {
        return file;
    }

    /** Copia de la lista de pedidos, en el orden del fichero. */
    public List<order> findAll() {
        return List.copyOf(orders);
    }

    /** Busca por id, ignorando espacios alrededor y mayúsculas/minúsculas. */
    public Optional<order> findById(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        String wanted = id.trim();
        return orders.stream()
                .filter(o -> o.getId() != null && o.getId().trim().equalsIgnoreCase(wanted))
                .findFirst();
    }

    /** Da de alta un pedido. El id tiene que ser único en la lista. */
    public void add(order newOrder) {
        if (newOrder == null || newOrder.getId() == null || newOrder.getId().isBlank()) {
            throw new IllegalArgumentException("El ID del pedido es obligatorio.");
        }
        String id = newOrder.getId().trim();
        if (findById(id).isPresent()) {
            throw new IllegalArgumentException("Ya existe un pedido con el ID '" + id + "'.");
        }
        List<article> articles = newOrder.getArticulos();
        if (articles == null || articles.isEmpty()) {
            throw new IllegalArgumentException("El pedido debe tener al menos un artículo.");
        }
        for (int i = 0; i < articles.size(); i++) {
            article a = articles.get(i);
            int n = i + 1;
            if (a == null || a.getNombre() == null || a.getNombre().isBlank()) {
                throw new IllegalArgumentException("Artículo " + n + ": el nombre es obligatorio.");
            }
            if (a.getPrecio() < 0) {
                throw new IllegalArgumentException("Artículo " + n + ": el precio unitario no puede ser negativo.");
            }
            checkQuantityAndDiscount(n, a.getCantidad(), a.getDescuento());
        }
        newOrder.setId(id);

        orders.add(newOrder);
        try {
            save();
        } catch (UncheckedIOException e) {
            orders.remove(orders.size() - 1);
            throw e;
        }
    }

    /** Borra el pedido con ese id. Devuelve false si no existía. */
    public boolean delete(String id) {
        Optional<order> found = findById(id);
        if (found.isEmpty()) {
            return false;
        }
        int index = orders.indexOf(found.get());
        orders.remove(index);
        try {
            save();
        } catch (UncheckedIOException e) {
            orders.add(index, found.get());
            throw e;
        }
        return true;
    }

    /**
     * Edita un pedido: solo cambia la cantidad y el descuento de cada artículo. Las listas van en el
     * mismo orden que los artículos del pedido; el nombre y el precio no se tocan.
     */
    public void updateArticles(String id, List<Integer> quantities, List<Double> discounts) {
        order current = findById(id)
                .orElseThrow(() -> new IllegalArgumentException("El pedido '" + id + "' no existe."));
        List<article> articles = current.getArticulos();
        if (quantities == null || discounts == null
                || quantities.size() != articles.size() || discounts.size() != articles.size()) {
            throw new IllegalArgumentException("Al editar no se pueden añadir ni quitar artículos.");
        }
        for (int i = 0; i < articles.size(); i++) {
            checkQuantityAndDiscount(i + 1, quantities.get(i), discounts.get(i));
        }

        List<Integer> oldQuantities = new ArrayList<>();
        List<Double> oldDiscounts = new ArrayList<>();
        for (int i = 0; i < articles.size(); i++) {
            article a = articles.get(i);
            oldQuantities.add(a.getCantidad());
            oldDiscounts.add(a.getDescuento());
            a.setCantidad(quantities.get(i));
            a.setDescuento(discounts.get(i));
        }
        try {
            save();
        } catch (UncheckedIOException e) {
            for (int i = 0; i < articles.size(); i++) {
                articles.get(i).setCantidad(oldQuantities.get(i));
                articles.get(i).setDescuento(oldDiscounts.get(i));
            }
            throw e;
        }
    }

    private static void checkQuantityAndDiscount(int n, Integer quantity, Double discount) {
        if (quantity == null || quantity <= 0) {
            throw new IllegalArgumentException("Artículo " + n + ": la cantidad debe ser mayor que 0.");
        }
        if (discount == null || discount < 0 || discount > 100) {
            throw new IllegalArgumentException("Artículo " + n + ": el descuento debe estar entre 0 y 100.");
        }
    }

    private void createFromSeed() throws IOException {
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        try (InputStream seed = OrderRepository.class.getResourceAsStream(SEED_RESOURCE)) {
            if (seed == null) {
                Files.writeString(file, "[]");
            } else {
                Files.copy(seed, file);
            }
        }
    }

    /** Sobrescribe el fichero con la lista actual (escribe en un temporal y lo mueve encima). */
    private void save() {
        Path tmp = null;
        try {
            tmp = Files.createTempFile(file.getParent(), "orders", ".json.tmp");
            MAPPER.writerWithDefaultPrettyPrinter().writeValue(tmp.toFile(), orders);
            try {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo guardar " + file, e);
        } finally {
            if (tmp != null) {
                try {
                    Files.deleteIfExists(tmp);
                } catch (IOException ignored) {
                    // si ya se movió no existe; si no se puede borrar, no afecta a los datos
                }
            }
        }
    }
}
