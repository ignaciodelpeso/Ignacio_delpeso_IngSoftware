package demo2.view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;

import demo2.model.article;
import demo2.model.order;
import demo2.service.ExchangeRateService;

public class OrderView extends JFrame {

    private static final String TITLE = "Gestión de pedidos";
    private static final String[] ARTICLE_COLUMNS = {"Nombre", "Cantidad", "Precio unitario (€)", "Descuento %"};
    private static final int COL_NAME = 0;
    private static final int COL_QUANTITY = 1;
    private static final int COL_PRICE = 2;
    private static final int COL_DISCOUNT = 3;

    private JTextField searchField = new JTextField(10);
    private JButton searchButton = new JButton("Buscar");
    private JButton newButton = new JButton("Nuevo pedido");
    private JButton deleteButton = new JButton("Borrar");
    private JButton editButton = new JButton("Editar pedido");
    private JTextArea resultArea = new JTextArea(12, 50);
    private DefaultListModel<String> orderIdsModel = new DefaultListModel<>();
    private JList<String> orderList = new JList<>(orderIdsModel);

    public OrderView() {
        setTitle(TITLE);

        java.net.URL iconUrl = OrderView.class.getResource("/app.png");
        if (iconUrl != null) {
            setIconImage(new ImageIcon(iconUrl).getImage());
        }

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout(8, 8));

        // Arriba: búsqueda y acciones
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel("ID del pedido:"));
        top.add(searchField);
        top.add(searchButton);
        top.add(newButton);
        top.add(deleteButton);
        add(top, BorderLayout.NORTH);

        // Izquierda: lista de ids de pedidos
        orderList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JScrollPane listScroll = new JScrollPane(orderList);
        listScroll.setPreferredSize(new Dimension(130, 0));
        listScroll.setBorder(BorderFactory.createTitledBorder("Pedidos"));
        add(listScroll, BorderLayout.WEST);

        // Centro: detalle del pedido y botón de editar
        resultArea.setEditable(false);
        JPanel detail = new JPanel(new BorderLayout(4, 4));
        detail.setBorder(BorderFactory.createTitledBorder("Detalle"));
        detail.add(new JScrollPane(resultArea), BorderLayout.CENTER);
        JPanel detailButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        editButton.setEnabled(false);
        detailButtons.add(editButton);
        detail.add(detailButtons, BorderLayout.SOUTH);
        add(detail, BorderLayout.CENTER);

        getRootPane().setDefaultButton(searchButton);
        pack();
        setLocationRelativeTo(null);
        setVisible(true);
    }

    public String getSearchId() {
        return searchField.getText().trim();
    }

    public void setSearchId(String id) {
        searchField.setText(id);
    }

    public JButton getSearchButton() {
        return searchButton;
    }

    public JButton getNewButton() {
        return newButton;
    }

    public JButton getDeleteButton() {
        return deleteButton;
    }

    public JButton getEditButton() {
        return editButton;
    }

    public JList<String> getOrderList() {
        return orderList;
    }

    /** Sustituye los ids que se muestran en la lista de la izquierda. */
    public void setOrderIds(List<String> ids) {
        orderIdsModel.clear();
        ids.forEach(orderIdsModel::addElement);
    }

    public void selectOrderId(String id) {
        if (id == null) {
            orderList.clearSelection();
        } else {
            orderList.setSelectedValue(id, true);
        }
    }

    public void clearDetails() {
        resultArea.setText("");
        editButton.setEnabled(false);
    }

    public void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Error", JOptionPane.ERROR_MESSAGE);
    }

    public void showInfo(String message) {
        JOptionPane.showMessageDialog(this, message, TITLE, JOptionPane.INFORMATION_MESSAGE);
    }

    public boolean confirm(String message) {
        return JOptionPane.showConfirmDialog(this, message, "Confirmar",
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION;
    }

    public void displayOrder(order order, ExchangeRateService.Rate rate) {
        editButton.setEnabled(order != null);
        if (order == null) {
            resultArea.setText("Pedido no encontrado.");
            return;
        }

        double r = rate.value();
        StringBuilder sb = new StringBuilder();
        sb.append("Pedido ").append(order.getId()).append(":\n");
        for (article a : order.getArticulos()) {
            sb.append(a.getNombre())
              .append(" x").append(a.getCantidad())
              .append(" @ ").append(String.format(Locale.US, "%.2f", a.getPrecio())).append("€")
              .append(" (descuento ").append(a.getDescuento()).append("%)")
              .append(" = ").append(String.format(Locale.US, "%.2f", a.getDiscountedAmount())).append("€\n");
        }
        sb.append(String.format(Locale.US, "Total bruto: %.2f€ / %.2f$%n",
                order.getGrossTotal(), order.getGrossTotal() * r));
        sb.append(String.format(Locale.US, "Total con descuento: %.2f€ / %.2f$%n",
                order.getDiscountedTotal(), order.getDiscountedTotal() * r));
        sb.append(String.format(Locale.US, "Tipo de cambio: 1 EUR = %.4f USD", r));
        sb.append(rate.live() ? " (en vivo, Frankfurter/BCE)"
                              : " (servicio no disponible, se usa el valor de respaldo)");
        resultArea.setText(sb.toString());
    }

    // ---------------------------------------------------------------------
    // Formularios de alta y edición (diálogos modales)
    // ---------------------------------------------------------------------

    /**
     * Formulario de nuevo pedido. Al pulsar Guardar se llama a {@code onSave} con el pedido introducido;
     * si lanza un error (p. ej. id repetido) se muestra y el formulario sigue abierto con los datos.
     *
     * @return true si se guardó, false si se canceló
     */
    public boolean showNewOrderForm(Consumer<order> onSave) {
        JTextField idField = new JTextField(12);
        DefaultTableModel model = articleModel(false);
        model.addRow(new Object[] {"", "1", "0", "0"});
        JTable table = articleTable(model);

        JButton addRow = new JButton("Añadir artículo");
        JButton removeRow = new JButton("Quitar artículo");
        addRow.addActionListener(e -> model.addRow(new Object[] {"", "1", "0", "0"}));
        removeRow.addActionListener(e -> {
            stopEditing(table);
            if (model.getRowCount() == 0) {
                return;
            }
            int row = table.getSelectedRow();
            model.removeRow(row >= 0 ? row : model.getRowCount() - 1);
        });

        JPanel extra = new JPanel(new FlowLayout(FlowLayout.LEFT));
        extra.add(addRow);
        extra.add(removeRow);

        return showForm("Nuevo pedido", idField, table, extra, () -> {
            if (model.getRowCount() == 0) {
                throw new IllegalArgumentException("Añade al menos un artículo.");
            }
            List<article> articles = new ArrayList<>();
            for (int row = 0; row < model.getRowCount(); row++) {
                int n = row + 1;
                articles.add(new article(
                        text(model, row, COL_NAME),
                        parseInt(model, row, COL_QUANTITY, n, "la cantidad"),
                        parseDouble(model, row, COL_PRICE, n, "el precio unitario"),
                        parseDouble(model, row, COL_DISCOUNT, n, "el descuento")));
            }
            onSave.accept(new order(idField.getText().trim(), articles));
        });
    }

    /**
     * Formulario de edición de {@code existing}: solo se pueden cambiar la cantidad y el descuento
     * de cada artículo. Al guardar se llama a {@code onSave} con las cantidades y los descuentos,
     * en el mismo orden que los artículos.
     *
     * @return true si se guardó, false si se canceló
     */
    public boolean showEditOrderForm(order existing, BiConsumer<List<Integer>, List<Double>> onSave) {
        JTextField idField = new JTextField(existing.getId(), 12);
        idField.setEditable(false);
        DefaultTableModel model = articleModel(true);
        for (article a : existing.getArticulos()) {
            model.addRow(new Object[] {
                    a.getNombre(),
                    String.valueOf(a.getCantidad()),
                    String.format(Locale.US, "%.2f", a.getPrecio()),
                    String.valueOf(a.getDescuento())});
        }
        JTable table = articleTable(model);

        JPanel extra = new JPanel(new FlowLayout(FlowLayout.LEFT));
        extra.add(new JLabel("Solo se pueden cambiar la cantidad y el descuento."));

        return showForm("Editar pedido " + existing.getId(), idField, table, extra, () -> {
            List<Integer> quantities = new ArrayList<>();
            List<Double> discounts = new ArrayList<>();
            for (int row = 0; row < model.getRowCount(); row++) {
                int n = row + 1;
                quantities.add(parseInt(model, row, COL_QUANTITY, n, "la cantidad"));
                discounts.add(parseDouble(model, row, COL_DISCOUNT, n, "el descuento"));
            }
            onSave.accept(quantities, discounts);
        });
    }

    /** Monta el diálogo común: id arriba, tabla de artículos en el centro y botones abajo. */
    private boolean showForm(String title, JTextField idField, JTable table, JPanel extra, Runnable save) {
        JDialog dialog = new JDialog(this, title, true);
        dialog.setLayout(new BorderLayout(8, 8));

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel("ID del pedido:"));
        top.add(idField);
        dialog.add(top, BorderLayout.NORTH);

        JScrollPane scroll = new JScrollPane(table);
        scroll.setPreferredSize(new Dimension(560, 170));
        scroll.setBorder(BorderFactory.createTitledBorder("Artículos"));
        dialog.add(scroll, BorderLayout.CENTER);

        boolean[] saved = {false};
        JButton saveButton = new JButton("Guardar");
        JButton cancelButton = new JButton("Cancelar");
        saveButton.addActionListener(e -> {
            stopEditing(table);
            try {
                save.run();
                saved[0] = true;
                dialog.dispose();
            } catch (IllegalArgumentException | UncheckedIOException ex) {
                JOptionPane.showMessageDialog(dialog, ex.getMessage(), "Datos no válidos", JOptionPane.ERROR_MESSAGE);
            }
        });
        cancelButton.addActionListener(e -> dialog.dispose());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(saveButton);
        buttons.add(cancelButton);
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(extra, BorderLayout.WEST);
        bottom.add(buttons, BorderLayout.EAST);
        dialog.add(bottom, BorderLayout.SOUTH);

        dialog.getRootPane().setDefaultButton(saveButton);
        dialog.pack();
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true); // bloquea hasta que se cierra
        return saved[0];
    }

    /** Modelo de la tabla de artículos; en edición solo son editables cantidad y descuento. */
    private static DefaultTableModel articleModel(boolean editMode) {
        return new DefaultTableModel(ARTICLE_COLUMNS, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return !editMode || column == COL_QUANTITY || column == COL_DISCOUNT;
            }
        };
    }

    private static JTable articleTable(DefaultTableModel model) {
        JTable table = new JTable(model);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        return table;
    }

    /** Confirma el valor que se esté escribiendo en una celda antes de leer la tabla. */
    private static void stopEditing(JTable table) {
        if (table.isEditing()) {
            table.getCellEditor().stopCellEditing();
        }
    }

    private static String text(DefaultTableModel model, int row, int col) {
        Object value = model.getValueAt(row, col);
        return value == null ? "" : value.toString().trim();
    }

    private static int parseInt(DefaultTableModel model, int row, int col, int n, String field) {
        try {
            return Integer.parseInt(text(model, row, col));
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Artículo " + n + ": " + field + " debe ser un número entero.");
        }
    }

    private static double parseDouble(DefaultTableModel model, int row, int col, int n, String field) {
        try {
            return Double.parseDouble(text(model, row, col).replace(',', '.'));
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Artículo " + n + ": " + field + " debe ser un número.");
        }
    }
}
