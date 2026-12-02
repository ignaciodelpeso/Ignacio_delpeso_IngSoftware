package demo2;

import java.nio.file.Path;

import javax.swing.SwingUtilities;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import demo2.controller.OrderController;
import demo2.model.order;
import demo2.repository.OrderRepository;
import demo2.view.OrderView;

public class Main {

    /** Fichero JSON que hace de base de datos (en la carpeta desde la que se ejecuta la app). */
    public static final Path DATABASE_FILE = Path.of("orders.json");

    public static void main(String[] args) {
        System.setProperty("org.slf4j.simpleLogger.defaultLogLevel", "debug");
        Logger log = LoggerFactory.getLogger(Main.class);

        OrderRepository repository = new OrderRepository(DATABASE_FILE);
        log.debug("Orders database: {}", repository.getFile());

        for (order o : repository.findAll()) {
            log.debug("Loaded order: {}", o.getId());
        }

        // Initialize MVC (Swing debe crearse en su propio hilo)
        SwingUtilities.invokeLater(() -> {
            OrderView view = new OrderView();
            new OrderController(view, repository);
        });
    }
}
