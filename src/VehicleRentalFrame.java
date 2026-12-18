import javax.swing.*; // Các thành phần giao diện Swing (JFrame, JPanel, JTable...)
import javax.swing.border.EmptyBorder; // Tạo khoảng đệm bên trong thẻ/khung
import javax.swing.event.DocumentEvent; // Sự kiện khi gõ vào ô tìm kiếm
import javax.swing.event.DocumentListener; // Lắng nghe thay đổi nội dung ô tìm kiếm
import javax.swing.table.DefaultTableCellRenderer; // Tùy biến màu sắc từng ô trong JTable
import javax.swing.table.DefaultTableModel; // Quản lý dữ liệu hàng/cột của bảng
import javax.swing.table.JTableHeader; // Tùy biến phần tiêu đề cột của bảng
import java.awt.*; // Layout, màu sắc, font chữ, kích thước
import java.sql.SQLException; // Bắt lỗi truy vấn SQL Server
import java.text.NumberFormat; // Định dạng số tiền VND
import java.util.ArrayList; // Danh sách lưu các đối tượng Vehicle
import java.util.List; // Interface danh sách
import java.util.Locale; // Cấu hình định dạng vùng Việt Nam

// Phải là VehicleRentalFrame (không phải VehicleRepository) để hết lỗi Duplicate class
public class VehicleRentalFrame extends JFrame {

    // Bảng màu giao diện Windows sáng nhẹ
    private static final Color BG_APP = new Color(0xF4, 0xF6, 0xF9);
    private static final Color BG_CARD = Color.WHITE;
    private static final Color PRIMARY = new Color(0x1D, 0x4E, 0xD8);
    private static final Color SUCCESS = new Color(0x15, 0x80, 0x3D);
    private static final Color WARNING = new Color(0xB4, 0x53, 0x09);
    private static final Color BORDER = new Color(0xE2, 0xE8, 0xF0);
    private static final Color TEXT_MAIN = new Color(0x0F, 0x17, 0x2A);
    private static final Color TEXT_MUTED = new Color(0x64, 0x74, 0x8B);

    private final VehicleRepository repository = new VehicleRepository(); // Cầu nối đọc/ghi SQL Server
    private final List<Vehicle> vehicles = new ArrayList<>(); // Danh sách xe đang hiển thị

    private final DefaultTableModel tableModel; // Model của bảng danh sách xe
    private final JTable table; // Bảng danh sách xe

    // 4 thẻ KPI phía trên
    private final JLabel lblTotalCount = new JLabel("0");
    private final JLabel lblAvailableCount = new JLabel("0");
    private final JLabel lblRentedCount = new JLabel("0");
    private final JLabel lblEstimatedCost = new JLabel("0 VND");

    // Các ô nhập liệu thêm phương tiện mới
    private final JTextField txtId = new JTextField();
    private final JComboBox<String> cboType = new JComboBox<>(new String[]{"Ô tô (Car)", "Xe máy (Motorbike)"});
    private final JTextField txtBrand = new JTextField();
    private final JTextField txtPrice = new JTextField();
    private final JLabel lblSpec = new JLabel("Số ghế ngồi");
    private final JTextField txtSpec = new JTextField();

    // Các ô nhập liệu cho thuê, số ngày và tìm kiếm
    private final JTextField txtCustomer = new JTextField();
    private final JSpinner spnDays = new JSpinner(new SpinnerNumberModel(3, 1, 365, 1));
    private final JTextField txtSearch = new JTextField();

    private final NumberFormat vndFormat = NumberFormat.getInstance(new Locale("vi", "VN"));

    public VehicleRentalFrame() {
        setTitle("Vehicle Rental System — Quản lý phương tiện");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1220, 760);
        setMinimumSize(new Dimension(1020, 620));
        setLocationRelativeTo(null); // Căn giữa cửa sổ

        JPanel root = new JPanel(new BorderLayout(16, 16));
        root.setBackground(BG_APP);
        root.setBorder(new EmptyBorder(16, 18, 16, 18));
        setContentPane(root);

        root.add(buildHeader(), BorderLayout.NORTH); // Header + KPI

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT); // Chia trái (bảng) - phải (form)
        split.setBorder(null);
        split.setOpaque(false);
        split.setResizeWeight(0.68);
        split.setDividerSize(12);

        String[] columns = {"Mã xe", "Loại", "Thương hiệu", "Giá/ngày", "Thông số", "Trạng thái"};
        tableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false; // Khóa sửa trực tiếp trên bảng
            }
        };
        table = new JTable(tableModel);
        styleTable();

        split.setLeftComponent(buildTableCard());
        split.setRightComponent(buildRightPanel()); // Cột phải có JScrollPane để cuộn tới phần khách hàng
        root.add(split, BorderLayout.CENTER);

        bindEvents();
        reloadVehicles(); // Nạp dữ liệu từ SQL Server khi mở app
    }

    private JComponent buildHeader() {
        JPanel wrapper = new JPanel(new BorderLayout(0, 12));
        wrapper.setOpaque(false);

        JPanel titleRow = new JPanel(new BorderLayout());
        titleRow.setOpaque(false);

        JPanel titles = new JPanel();
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        titles.setOpaque(false);

        JLabel title = new JLabel("Hệ thống cho thuê phương tiện");
        title.setFont(new Font("Segoe UI", Font.BOLD, 22));
        title.setForeground(TEXT_MAIN);

        JLabel subtitle = new JLabel("SQL Server · VehicleRentalDB · Phụ phí ô tô (+10%) & ưu đãi xe máy (≥7 ngày -5%)");
        subtitle.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        subtitle.setForeground(TEXT_MUTED);

        titles.add(title);
        titles.add(Box.createVerticalStrut(2));
        titles.add(subtitle);

        JButton btnRefresh = createButton("Làm mới DB", BG_CARD, TEXT_MAIN, BORDER);
        btnRefresh.addActionListener(e -> reloadVehicles());

        titleRow.add(titles, BorderLayout.WEST);
        titleRow.add(btnRefresh, BorderLayout.EAST);

        JPanel kpiGrid = new JPanel(new GridLayout(1, 4, 12, 0));
        kpiGrid.setOpaque(false);
        kpiGrid.add(createKpiCard("Tổng phương tiện", lblTotalCount, PRIMARY));
        kpiGrid.add(createKpiCard("Đang trống", lblAvailableCount, SUCCESS));
        kpiGrid.add(createKpiCard("Đang cho thuê", lblRentedCount, WARNING));
        kpiGrid.add(createKpiCard("Ước tính xe chọn", lblEstimatedCost, TEXT_MAIN));

        wrapper.add(titleRow, BorderLayout.NORTH);
        wrapper.add(kpiGrid, BorderLayout.CENTER);
        return wrapper;
    }

    private JPanel createKpiCard(String label, JLabel valueLabel, Color accent) {
        JPanel card = createCard();
        card.setLayout(new BorderLayout(0, 6));
        valueLabel.setFont(new Font("Segoe UI", Font.BOLD, 20));
        valueLabel.setForeground(accent);

        JLabel lbl = new JLabel(label);
        lbl.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lbl.setForeground(TEXT_MUTED);

        card.add(lbl, BorderLayout.NORTH);
        card.add(valueLabel, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildTableCard() {
        JPanel card = createCard();
        card.setLayout(new BorderLayout(0, 12));

        JPanel topBar = new JPanel(new BorderLayout(10, 0));
        topBar.setOpaque(false);

        JLabel heading = new JLabel("Danh sách phương tiện");
        heading.setFont(new Font("Segoe UI", Font.BOLD, 15));
        heading.setForeground(TEXT_MAIN);

        txtSearch.setToolTipText("Tìm theo mã xe hoặc thương hiệu");
        txtSearch.setPreferredSize(new Dimension(240, 34));
        styleInput(txtSearch);

        topBar.add(heading, BorderLayout.WEST);
        topBar.add(txtSearch, BorderLayout.EAST);

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createLineBorder(BORDER));
        scroll.getViewport().setBackground(Color.WHITE);

        card.add(topBar, BorderLayout.NORTH);
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    private JComponent buildRightPanel() {
        JPanel right = new JPanel();
        right.setLayout(new BoxLayout(right, BoxLayout.Y_AXIS));
        right.setBackground(BG_APP);
        right.setBorder(new EmptyBorder(0, 0, 6, 4));

        JPanel addCard = buildAddVehicleCard();
        JPanel rentalCard = buildRentalActionCard();

        addCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        rentalCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        addCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, addCard.getPreferredSize().height));
        rentalCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, rentalCard.getPreferredSize().height));

        right.add(addCard);
        right.add(Box.createVerticalStrut(12));
        right.add(rentalCard);

        JScrollPane scroll = new JScrollPane(right); // Bọc cột phải để cuộn mượt khi màn hình thấp
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(BG_APP);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        return scroll;
    }

    private JPanel buildAddVehicleCard() {
        JPanel card = createCard();
        card.setLayout(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;

        JLabel heading = new JLabel("Thêm phương tiện mới");
        heading.setFont(new Font("Segoe UI", Font.BOLD, 15));
        heading.setForeground(TEXT_MAIN);
        gbc.gridy = 0;
        gbc.insets = new Insets(0, 0, 6, 0);
        card.add(heading, gbc);

        styleInput(txtId);
        styleInput(txtBrand);
        styleInput(txtPrice);
        styleInput(txtSpec);
        cboType.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        cboType.setPreferredSize(new Dimension(0, 32));

        addField(card, gbc, 1, "Mã phương tiện (VD: CAR01, BIKE01)", txtId);
        addField(card, gbc, 3, "Loại phương tiện", cboType);
        addField(card, gbc, 5, "Thương hiệu", txtBrand);
        addField(card, gbc, 7, "Giá thuê / ngày (VND)", txtPrice);
        addField(card, gbc, 9, "Số ghế ngồi", txtSpec);

        JButton btnAdd = createButton("Lưu vào Database", PRIMARY, Color.WHITE, PRIMARY);
        btnAdd.addActionListener(e -> handleAddVehicle());
        gbc.gridy = 11;
        gbc.insets = new Insets(8, 0, 0, 0);
        card.add(btnAdd, gbc);

        return card;
    }

    private JPanel buildRentalActionCard() {
        JPanel card = createCard();
        card.setLayout(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;

        JLabel heading = new JLabel("Cho thuê & Trả xe");
        heading.setFont(new Font("Segoe UI", Font.BOLD, 15));
        heading.setForeground(TEXT_MAIN);
        gbc.gridy = 0;
        gbc.insets = new Insets(0, 0, 6, 0);
        card.add(heading, gbc);

        styleInput(txtCustomer);
        ((JSpinner.DefaultEditor) spnDays.getEditor()).getTextField().setFont(new Font("Segoe UI", Font.PLAIN, 13));
        spnDays.setPreferredSize(new Dimension(0, 32));

        addField(card, gbc, 1, "Tên khách hàng", txtCustomer);
        addField(card, gbc, 3, "Số ngày thuê", spnDays);

        JPanel buttons = new JPanel(new GridLayout(1, 2, 10, 0));
        buttons.setOpaque(false);

        JButton btnRent = createButton("Xác nhận thuê", SUCCESS, Color.WHITE, SUCCESS);
        JButton btnReturn = createButton("Trả xe", BG_CARD, TEXT_MAIN, BORDER);

        btnRent.addActionListener(e -> handleRent());
        btnReturn.addActionListener(e -> handleReturn());

        buttons.add(btnRent);
        buttons.add(btnReturn);

        gbc.gridy = 5;
        gbc.insets = new Insets(8, 0, 0, 0);
        card.add(buttons, gbc);

        return card;
    }

    private void addField(JPanel panel, GridBagConstraints gbc, int row, String label, JComponent input) {
        JLabel lbl;
        if ("Số ghế ngồi".equals(label) || "Dung tích động cơ (cc)".equals(label)) {
            lblSpec.setText(label);
            lblSpec.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            lblSpec.setForeground(TEXT_MUTED);
            lbl = lblSpec;
        } else {
            lbl = new JLabel(label);
            lbl.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            lbl.setForeground(TEXT_MUTED);
        }

        gbc.gridy = row;
        gbc.insets = new Insets(3, 0, 1, 0);
        panel.add(lbl, gbc);

        gbc.gridy = row + 1;
        gbc.insets = new Insets(0, 0, 3, 0);
        panel.add(input, gbc);
    }

    private void bindEvents() {
        cboType.addActionListener(e -> { // Đổi nhãn thông số theo Car / Motorbike
            boolean isCar = cboType.getSelectedIndex() == 0;
            lblSpec.setText(isCar ? "Số ghế ngồi" : "Dung tích động cơ (cc)");
        });

        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateEstimatedCost();
            }
        });

        spnDays.addChangeListener(e -> updateEstimatedCost());

        txtSearch.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { renderTable(); }
            @Override public void removeUpdate(DocumentEvent e) { renderTable(); }
            @Override public void changedUpdate(DocumentEvent e) { renderTable(); }
        });
    }

    private void reloadVehicles() {
        try {
            vehicles.clear();
            vehicles.addAll(repository.findAll());
            renderTable();
            updateKpis();
        } catch (SQLException ex) {
            showError("Không thể tải dữ liệu từ SQL Server:\n" + ex.getMessage());
        }
    }

    private void renderTable() {
        String keyword = txtSearch.getText().trim().toLowerCase();
        tableModel.setRowCount(0);

        for (Vehicle v : vehicles) {
            boolean match = keyword.isEmpty()
                    || v.getId().toLowerCase().contains(keyword)
                    || v.getBrand().toLowerCase().contains(keyword);
            if (!match) continue;

            String type = (v instanceof Car) ? "Ô tô" : "Xe máy";
            String spec = (v instanceof Car c)
                    ? c.getNumberOfSeats() + " ghế"
                    : ((Motorbike) v).getEngineCapacity() + " cc";
            String status = v.isAvailable() ? "Còn trống" : "Đang thuê";

            tableModel.addRow(new Object[]{
                    v.getId(), type, v.getBrand(),
                    vndFormat.format(v.getRentalPrice()) + " đ",
                    spec, status
            });
        }
        updateEstimatedCost();
    }

    private Vehicle getSelectedVehicle() {
        int row = table.getSelectedRow();
        if (row < 0) return null;
        String id = String.valueOf(tableModel.getValueAt(row, 0));
        return vehicles.stream().filter(v -> v.getId().equals(id)).findFirst().orElse(null);
    }

    private void updateEstimatedCost() {
        Vehicle v = getSelectedVehicle();
        int days = (Integer) spnDays.getValue();
        if (v == null) {
            lblEstimatedCost.setText("0 VND");
            return;
        }
        double cost = v.calculateRentalCost(days);
        lblEstimatedCost.setText(vndFormat.format(Math.round(cost)) + " VND");
    }

    private void updateKpis() {
        long available = vehicles.stream().filter(Vehicle::isAvailable).count();
        long rented = vehicles.size() - available;
        lblTotalCount.setText(String.valueOf(vehicles.size()));
        lblAvailableCount.setText(String.valueOf(available));
        lblRentedCount.setText(String.valueOf(rented));
    }

    private void handleAddVehicle() {
        try {
            String id = txtId.getText().trim();
            String brand = txtBrand.getText().trim();
            if (id.isEmpty() || brand.isEmpty()) {
                throw new IllegalArgumentException("Vui lòng nhập đầy đủ mã xe và thương hiệu!");
            }
            double price = Double.parseDouble(txtPrice.getText().trim());
            int spec = Integer.parseInt(txtSpec.getText().trim());

            Vehicle vehicle = (cboType.getSelectedIndex() == 0)
                    ? new Car(id, brand, price, spec)
                    : new Motorbike(id, brand, price, spec);

            repository.insertVehicle(vehicle);
            txtId.setText("");
            txtBrand.setText("");
            txtPrice.setText("");
            txtSpec.setText("");
            reloadVehicles();
            JOptionPane.showMessageDialog(this, "Đã thêm phương tiện thành công!");
        } catch (NumberFormatException ex) {
            showError("Giá thuê và thông số phải là số hợp lệ!");
        } catch (Exception ex) {
            showError(ex.getMessage());
        }
    }

    private void handleRent() {
        Vehicle v = getSelectedVehicle();
        if (v == null) {
            showError("Hãy chọn một phương tiện trong bảng trước!");
            return;
        }
        String customer = txtCustomer.getText().trim();
        if (customer.isEmpty()) {
            showError("Vui lòng nhập tên khách hàng!");
            return;
        }
        int days = (Integer) spnDays.getValue();

        try {
            double total = v.calculateRentalCost(days);
            repository.rentVehicle(v, customer, days);
            txtCustomer.setText("");
            reloadVehicles();
            JOptionPane.showMessageDialog(this,
                    "Cho thuê thành công!\nTổng tiền (" + days + " ngày): "
                            + vndFormat.format(Math.round(total)) + " VND");
        } catch (Exception ex) {
            showError(ex.getMessage());
        }
    }

    private void handleReturn() {
        Vehicle v = getSelectedVehicle();
        if (v == null) {
            showError("Hãy chọn một phương tiện trong bảng trước!");
            return;
        }
        try {
            repository.returnVehicle(v);
            reloadVehicles();
            JOptionPane.showMessageDialog(this, "Đã trả xe " + v.getId() + " thành công!");
        } catch (Exception ex) {
            showError(ex.getMessage());
        }
    }

    private JPanel createCard() {
        JPanel p = new JPanel();
        p.setBackground(BG_CARD);
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                new EmptyBorder(12, 14, 12, 14)
        ));
        return p;
    }

    private void styleInput(JTextField tf) {
        tf.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        tf.setPreferredSize(new Dimension(0, 32));
        tf.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                new EmptyBorder(4, 10, 4, 10)
        ));
    }

    private JButton createButton(String text, Color bg, Color fg, Color borderColor) {
        JButton btn = new JButton(text);
        btn.setFont(new Font("Segoe UI", Font.BOLD, 13));
        btn.setBackground(bg);
        btn.setForeground(fg);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setPreferredSize(new Dimension(0, 35));
        btn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(borderColor),
                new EmptyBorder(6, 14, 6, 14)
        ));
        return btn;
    }

    private void styleTable() {
        table.setRowHeight(32);
        table.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        table.setSelectionBackground(new Color(0xDB, 0xEA, 0xFE));
        table.setSelectionForeground(TEXT_MAIN);
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension(0, 0));

        JTableHeader header = table.getTableHeader();
        header.setFont(new Font("Segoe UI", Font.BOLD, 13));
        header.setBackground(new Color(0xF8, 0xFA, 0xFC));
        header.setForeground(TEXT_MUTED);
        header.setPreferredSize(new Dimension(0, 36));

        table.getColumnModel().getColumn(5).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object val, boolean isSel,
                                                           boolean hasFocus, int row, int col) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(t, val, isSel, hasFocus, row, col);
                lbl.setFont(new Font("Segoe UI", Font.BOLD, 12));
                lbl.setForeground("Còn trống".equals(val) ? SUCCESS : WARNING);
                return lbl;
            }
        });
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Thông báo lỗi", JOptionPane.ERROR_MESSAGE);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
            }
            new VehicleRentalFrame().setVisible(true);
        });
    }
}