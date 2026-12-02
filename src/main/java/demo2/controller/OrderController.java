package demo2.controller;

import java.io.UncheckedIOException;
import java.util.Optional;

import javax.swing.SwingWorker;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import demo2.model.order;
import demo2.repository.OrderRepository;
import demo2.service.ExchangeRateService;
import demo2.view.OrderView;

public class OrderController {

    private static final Logger log = LoggerFactory.getLogger(OrderController.class);
    private final ExchangeRateService rateService = new ExchangeRateService();

    OrderView view;
    private final OrderRepository repository;

    /** Pedido mostrado en el detalle (el que modifica "Editar pedido"). */
    private order currentOrder;
    /** Evita que los cambios de selección hechos por código vuelvan a lanzar una búsqueda. */
    private boolean updatingSelection;

    public OrderController(OrderView view, OrderRepository repository) {
        this.view = view;
        this.repository = repository;

        refreshList();

        view.getSearchButton().addActionListener(e -> searchOrder());
        view.getNewButton().addActionListener(e -> createOrder());
        view.getDeleteButton().addActionListener(e -> deleteOrder());
        view.getEditButton().addActionListener(e -> editOrder());
        view.getOrderList().addListSelectionListener(e -> {
            String selected = view.getOrderList().getSelectedValue();
            if (!e.getValueIsAdjusting() && !updatingSelection && selected != null) {
                view.setSearchId(selected);
                searchOrder();
            }
        });
    }

    /** Vuelve a cargar en la vista la lista de ids. */
    private void refreshList() {
        updatingSelection = true;
        try {
            view.setOrderIds(repository.findAll().stream().map(order::getId).toList());
        } finally {
            updatingSelection = false;
        }
    }

    private void select(String id) {
        updatingSelection = true;
        try {
            view.selectOrderId(id);
        } finally {
            updatingSelection = false;
        }
    }

    private void searchOrder() {
        String id = view.getSearchId();
        log.debug("Searching order: {}", id);

        order found = repository.findById(id).orElse(null);
        currentOrder = found;

        if (found == null) {
            select(null);
            view.displayOrder(null, new ExchangeRateService.Rate(ExchangeRateService.FALLBACK_RATE, false));
            return;
        }
        select(found.getId());

        // La consulta HTTP se hace fuera del hilo de Swing para no congelar la ventana.
        new SwingWorker<ExchangeRateService.Rate, Void>() {
            @Override
            protected ExchangeRateService.Rate doInBackground() {
                return rateService.getEurUsdRate();
            }

            @Override
            protected void done() {
                if (currentOrder != found) {
                    return; // mientras tanto se ha buscado otro pedido
                }
                try {
                    view.displayOrder(found, get());
                } catch (Exception ex) {
                    view.displayOrder(found, new ExchangeRateService.Rate(ExchangeRateService.FALLBACK_RATE, false));
                }
            }
        }
        .execute();
    }

    private void showOrder(String id) {
        view.setSearchId(id);
        searchOrder();
    }

    private void createOrder() {
        order[] created = new order[1];
        boolean saved = view.showNewOrderForm(newOrder -> {
            repository.add(newOrder); // lanza IllegalArgumentException si el id ya existe o hay datos no válidos
            created[0] = newOrder;
        });
        if (!saved) {
            return;
        }
        log.debug("Order created: {}", created[0].getId());
        refreshList();
        showOrder(created[0].getId());
    }

    private void deleteOrder() {
        String id = view.getSearchId();
        if (id.isEmpty()) {
            view.showInfo("Selecciona un pedido de la lista o escribe su ID.");
            return;
        }
        Optional<order> found = repository.findById(id);
        if (found.isEmpty()) {
            view.showError("El pedido '" + id + "' no existe.");
            return;
        }
        String realId = found.get().getId();
        if (!view.confirm("¿Borrar el pedido " + realId + "? No se puede deshacer.")) {
            return;
        }
        try {
            repository.delete(realId);
        } catch (UncheckedIOException ex) {
            view.showError(ex.getMessage());
            return;
        }
        log.debug("Order deleted: {}", realId);
        currentOrder = null;
        refreshList();
        view.setSearchId("");
        view.clearDetails();
        view.showInfo("Pedido " + realId + " borrado.");
    }

    private void editOrder() {
        if (currentOrder == null) {
            view.showInfo("Busca o selecciona un pedido primero.");
            return;
        }
        String id = currentOrder.getId();
        boolean saved = view.showEditOrderForm(currentOrder,
                (quantities, discounts) -> repository.updateArticles(id, quantities, discounts));
        if (!saved) {
            return;
        }
        log.debug("Order updated: {}", id);
        showOrder(id);
    }
}
