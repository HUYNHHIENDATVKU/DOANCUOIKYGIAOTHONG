import java.sql.Connection; // Kết nối JDBC tới SQL Server
import java.sql.PreparedStatement; // Câu lệnh SQL tham số hóa (tránh SQL injection)
import java.sql.ResultSet; // Tập kết quả trả về từ truy vấn SELECT
import java.sql.ResultSetMetaData; // Metadata để đọc tên cột thực tế của ResultSet
import java.sql.SQLException; // Ngoại lệ lỗi thao tác cơ sở dữ liệu
import java.util.ArrayList; // Danh sách động lưu các đối tượng Vehicle
import java.util.HashSet; // Tập hợp lưu tên cột không trùng
import java.util.LinkedHashMap; // Map giữ thứ tự để tra cứu tên cột không phân biệt hoa/thường
import java.util.LinkedHashSet; // Tập hợp giữ thứ tự chèn (tránh trùng ứng viên status)
import java.util.List; // Interface danh sách
import java.util.Locale; // Chuẩn hóa chữ thường không phụ thuộc locale hệ thống
import java.util.Map; // Interface Map
import java.util.Set; // Interface tập hợp
import java.util.regex.Matcher; // Khớp biểu thức chính quy bóc chuỗi trong CHECK constraint
import java.util.regex.Pattern; // Mẫu regex cho chuỗi SQL

// Lớp Repository: xử lý toàn bộ truy vấn và ghi dữ liệu SQL Server tách khỏi Swing UI
public class VehicleRepository {

    // Mẫu bóc các chuỗi literal trong định nghĩa CHECK của SQL Server (VD: N'Đang thuê', 'ACTIVE')
    private static final Pattern SQL_STRING_LITERAL = Pattern.compile("N?'([^']*)'");

    // ================= LẤY DANH SÁCH PHƯƠNG TIỆN =================
    public List<Vehicle> findAll() throws SQLException {
        List<Vehicle> list = new ArrayList<>(); // Danh sách kết quả trả về cho giao diện

        // Ưu tiên đọc từ View vw_VehicleDetails; nếu không có thì JOIN trực tiếp các bảng gốc
        String sql = hasObject("vw_VehicleDetails")
                ? "SELECT * FROM vw_VehicleDetails"
                : """
                  SELECT v.*, c.seat_count, m.engine_capacity
                  FROM dbo.Vehicles v
                  LEFT JOIN dbo.Cars c ON v.vehicle_id = c.vehicle_id
                  LEFT JOIN dbo.Motorbikes m ON v.vehicle_id = m.vehicle_id
                  """;

        try (Connection conn = DatabaseConfig.getConnection(); // Mở kết nối tới VehicleRentalDB
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            Set<String> cols = getColumnNames(rs.getMetaData()); // Lấy tập tên cột thật của kết quả

            while (rs.next()) {
                // Hỗ trợ cả snake_case (DB hiện tại) lẫn PascalCase
                String id = getStringAny(rs, cols, "vehicle_id", "VehicleId", "VehicleID", "id", "Id", "code");
                String type = getStringAny(rs, cols, "vehicle_type", "VehicleType", "Type", "type");
                String brand = getStringAny(rs, cols, "brand", "Brand");
                double price = getDoubleAny(rs, cols, "rental_price", "RentalPrice", "price_per_day", "DailyPrice");
                boolean available = getBooleanAny(rs, cols, "is_available", "IsAvailable", "available", "Available");

                int seats = getIntAny(rs, cols, "seat_count", "number_of_seats", "NumberOfSeats", "seats", "Seats");
                int cc = getIntAny(rs, cols, "engine_capacity", "EngineCapacity", "capacity", "cc", "CC");

                // Khởi tạo đúng lớp con theo loại xe (đa hình OOP)
                Vehicle v;
                boolean isCar = (type != null && (type.equalsIgnoreCase("CAR")
                        || type.equalsIgnoreCase("O to")
                        || type.equalsIgnoreCase("Ô tô")))
                        || ((type == null || type.isBlank()) && seats > 0);

                if (isCar) {
                    v = new Car(id, brand, price, seats > 0 ? seats : 4);
                } else {
                    v = new Motorbike(id, brand, price, cc > 0 ? cc : 110);
                }

                v.setAvailable(available); // Đồng bộ trạng thái trống/đang thuê từ DB
                list.add(v);
            }
        }

        // Sắp xếp theo mã xe ở phía Java để không lệ thuộc tên cột ORDER BY trong SQL
        list.sort((a, b) -> String.valueOf(a.getId()).compareToIgnoreCase(String.valueOf(b.getId())));
        return list;
    }

    // ================= THÊM PHƯƠNG TIỆN MỚI (TRANSACTION) =================
    public void insertVehicle(Vehicle v) throws SQLException {
        try (Connection conn = DatabaseConfig.getConnection()) {
            conn.setAutoCommit(false); // Bắt đầu transaction: lỗi ở bảng con thì rollback bảng cha
            try {
                boolean isCar = v instanceof Car; // Phân biệt Ô tô và Xe máy

                // Dò đúng tên cột thật của dbo.Vehicles
                String idCol = detectColumn(conn, "Vehicles", "vehicle_id", "VehicleId", "VehicleID", "id", "Id");
                String typeCol = detectColumn(conn, "Vehicles", "vehicle_type", "VehicleType", "Type");
                String brandCol = detectColumn(conn, "Vehicles", "brand", "Brand");
                String priceCol = detectColumn(conn, "Vehicles", "rental_price", "RentalPrice", "price_per_day", "DailyPrice");
                String availCol = detectColumn(conn, "Vehicles", "is_available", "IsAvailable", "available", "Available");

                String insertVehicleSql = "INSERT INTO dbo.Vehicles ("
                        + idCol + ", " + typeCol + ", " + brandCol + ", " + priceCol + ", " + availCol
                        + ") VALUES (?, ?, ?, ?, ?)";

                try (PreparedStatement ps = conn.prepareStatement(insertVehicleSql)) {
                    ps.setString(1, v.getId()); // Mã phương tiện
                    ps.setString(2, isCar ? "CAR" : "MOTORBIKE"); // Loại phương tiện
                    ps.setString(3, v.getBrand()); // Thương hiệu
                    ps.setDouble(4, v.getRentalPrice()); // Giá thuê/ngày
                    ps.setBoolean(5, v.isAvailable()); // Trạng thái ban đầu
                    ps.executeUpdate();
                }

                if (isCar) {
                    Car car = (Car) v; // Ép kiểu về Car để lấy số ghế
                    String carIdCol = detectColumn(conn, "Cars", "vehicle_id", "VehicleId", "VehicleID", "id", "Id");
                    String seatCol = detectColumn(conn, "Cars", "seat_count", "number_of_seats", "NumberOfSeats", "seats", "Seats");
                    String carSql = "INSERT INTO dbo.Cars (" + carIdCol + ", " + seatCol + ") VALUES (?, ?)";

                    try (PreparedStatement ps = conn.prepareStatement(carSql)) {
                        ps.setString(1, car.getId());
                        ps.setInt(2, car.getNumberOfSeats());
                        ps.executeUpdate();
                    }
                } else {
                    Motorbike bike = (Motorbike) v; // Ép kiểu về Motorbike để lấy dung tích cc
                    String bikeIdCol = detectColumn(conn, "Motorbikes", "vehicle_id", "VehicleId", "VehicleID", "id", "Id");
                    String ccCol = detectColumn(conn, "Motorbikes", "engine_capacity", "EngineCapacity", "capacity", "cc", "CC");
                    String bikeSql = "INSERT INTO dbo.Motorbikes (" + bikeIdCol + ", " + ccCol + ") VALUES (?, ?)";

                    try (PreparedStatement ps = conn.prepareStatement(bikeSql)) {
                        ps.setString(1, bike.getId());
                        ps.setInt(2, bike.getEngineCapacity());
                        ps.executeUpdate();
                    }
                }

                conn.commit(); // Lưu thành công cả bảng cha và bảng con
            } catch (SQLException ex) {
                conn.rollback(); // Hủy toàn bộ thay đổi nếu có lỗi SQL
                throw ex;
            } finally {
                conn.setAutoCommit(true); // Khôi phục chế độ auto-commit
            }
        }
    }

    // ================= CHO THUÊ XE & LƯU BẢNG RENTALS =================
    public void rentVehicle(Vehicle v, String customerName, int days) throws SQLException {
        double totalCost = v.calculateRentalCost(days); // Tính tiền theo phụ phí Car / ưu đãi Motorbike
        v.rent(); // Chặn thuê nếu xe đang bận và đổi trạng thái trong OOP

        try (Connection conn = DatabaseConfig.getConnection()) {
            conn.setAutoCommit(false);
            try {
                String idCol = detectColumn(conn, "Vehicles", "vehicle_id", "VehicleId", "VehicleID", "id", "Id");
                String availCol = detectColumn(conn, "Vehicles", "is_available", "IsAvailable", "available", "Available");

                // Cập nhật xe sang trạng thái đang thuê (0)
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE dbo.Vehicles SET " + availCol + " = 0 WHERE " + idCol + " = ?")) {
                    ps.setString(1, v.getId());
                    ps.executeUpdate();
                }

                // Dò tên cột của dbo.Rentals
                String rIdCol = detectColumn(conn, "Rentals", "vehicle_id", "VehicleId", "VehicleID", "id", "Id");
                String custCol = detectColumn(conn, "Rentals", "customer_name", "CustomerName", "customer");
                String daysCol = detectColumn(conn, "Rentals", "rental_days", "RentalDays", "days");
                String totalCol = detectColumn(conn, "Rentals", "total_amount", "total_cost", "TotalCost", "total_price");
                String statusCol = detectColumn(conn, "Rentals", "status", "Status");
                String rentDateCol = detectColumnOptional(conn, "Rentals", "rent_date", "RentDate", "rental_date");

                String insertRentalSql = rentDateCol != null
                        ? "INSERT INTO dbo.Rentals ("
                        + rIdCol + ", " + custCol + ", " + rentDateCol + ", " + daysCol + ", " + totalCol + ", " + statusCol
                        + ") VALUES (?, ?, GETDATE(), ?, ?, ?)"
                        : "INSERT INTO dbo.Rentals ("
                        + rIdCol + ", " + custCol + ", " + daysCol + ", " + totalCol + ", " + statusCol
                        + ") VALUES (?, ?, ?, ?, ?)";

                // Lấy danh sách giá trị trạng thái "đang thuê" ưu tiên từ CHECK + dữ liệu cũ
                List<String> candidates = getRentalStatusCandidates(conn, statusCol, true);
                SQLException lastCheckError = null;
                boolean inserted = false;

                for (String statusVal : candidates) {
                    try (PreparedStatement ps = conn.prepareStatement(insertRentalSql)) {
                        ps.setString(1, v.getId());       // Mã xe được thuê
                        ps.setString(2, customerName);    // Tên khách hàng
                        ps.setInt(3, days);               // Số ngày thuê
                        ps.setDouble(4, totalCost);       // Tổng tiền lưu vào total_amount
                        ps.setString(5, statusVal);       // Thử giá trị trạng thái hợp lệ với CK_Rentals_Status
                        ps.executeUpdate();
                        inserted = true;
                        break;
                    } catch (SQLException ex) {
                        if (isStatusCheckConflict(ex)) {
                            lastCheckError = ex; // Thử ứng viên tiếp theo nếu chỉ lệch giá trị CHECK
                        } else {
                            throw ex; // Lỗi khác (khóa ngoại, kiểu dữ liệu...) thì ném ngay
                        }
                    }
                }

                if (!inserted) {
                    // Đính kèm danh sách chuỗi bóc được từ CHECK để dễ đối chiếu nếu vẫn xung đột
                    List<String> allowed = extractConstraintLiterals(conn, "Rentals", statusCol);
                    throw new SQLException("Vi phạm CK_Rentals_Status khi thêm phiếu thuê. "
                            + "Giá trị tìm thấy trong CHECK: " + allowed, lastCheckError);
                }

                conn.commit();
            } catch (SQLException ex) {
                conn.rollback();
                v.returnVehicle(); // Hoàn tác trạng thái OOP nếu DB lỗi
                throw ex;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    // ================= TRẢ XE & CẬP NHẬT RENTALS =================
    public void returnVehicle(Vehicle v) throws SQLException {
        v.returnVehicle(); // Chặn trả xe nếu xe đang trống và đổi trạng thái trong OOP

        try (Connection conn = DatabaseConfig.getConnection()) {
            conn.setAutoCommit(false);
            try {
                String idCol = detectColumn(conn, "Vehicles", "vehicle_id", "VehicleId", "VehicleID", "id", "Id");
                String availCol = detectColumn(conn, "Vehicles", "is_available", "IsAvailable", "available", "Available");

                // Cập nhật xe về trạng thái còn trống (1)
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE dbo.Vehicles SET " + availCol + " = 1 WHERE " + idCol + " = ?")) {
                    ps.setString(1, v.getId());
                    ps.executeUpdate();
                }

                // Đóng phiếu thuê đang mở và ghi ngày trả vào return_date nếu có
                String rIdCol = detectColumn(conn, "Rentals", "vehicle_id", "VehicleId", "VehicleID", "id", "Id");
                String statusCol = detectColumn(conn, "Rentals", "status", "Status");
                String returnedCol = detectColumnOptional(conn, "Rentals", "return_date", "returned_at", "ReturnedAt");

                List<String> openStatuses = getRentalStatusCandidates(conn, statusCol, true);
                List<String> closedCandidates = getRentalStatusCandidates(conn, statusCol, false);

                StringBuilder placeholders = new StringBuilder();
                for (int i = 0; i < openStatuses.size(); i++) {
                    if (i > 0) placeholders.append(", ");
                    placeholders.append("?");
                }

                String updateRentalSql = returnedCol != null
                        ? "UPDATE dbo.Rentals SET " + statusCol + " = ?, " + returnedCol + " = GETDATE() "
                        + "WHERE " + rIdCol + " = ? AND " + statusCol + " IN (" + placeholders + ")"
                        : "UPDATE dbo.Rentals SET " + statusCol + " = ? "
                        + "WHERE " + rIdCol + " = ? AND " + statusCol + " IN (" + placeholders + ")";

                SQLException lastCheckError = null;
                boolean updated = false;

                for (String closedVal : closedCandidates) {
                    try (PreparedStatement ps = conn.prepareStatement(updateRentalSql)) {
                        ps.setString(1, closedVal); // Trạng thái đã trả
                        ps.setString(2, v.getId());   // Mã xe cần trả
                        for (int i = 0; i < openStatuses.size(); i++) {
                            ps.setString(3 + i, openStatuses.get(i));
                        }
                        ps.executeUpdate();
                        updated = true;
                        break;
                    } catch (SQLException ex) {
                        if (isStatusCheckConflict(ex)) {
                            lastCheckError = ex;
                        } else {
                            throw ex;
                        }
                    }
                }

                if (!updated && lastCheckError != null) {
                    throw lastCheckError;
                }

                conn.commit();
            } catch (SQLException ex) {
                conn.rollback();
                v.rent(); // Hoàn tác trạng thái OOP nếu DB lỗi
                throw ex;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    // ================= TỰ DÒ & XỬ LÝ CK_RENTALS_STATUS =================
    // Kiểm tra có phải lỗi CHECK constraint của cột status hay không
    private boolean isStatusCheckConflict(SQLException ex) {
        String msg = ex.getMessage();
        if (msg == null) return false;
        String lower = msg.toLowerCase(Locale.ROOT);
        return lower.contains("ck_rentals_status") || (lower.contains("check constraint") && lower.contains("status"));
    }

    // Tổng hợp danh sách ứng viên status theo thứ tự ưu tiên: CHECK literals -> dữ liệu cũ -> từ khóa phổ biến
    private List<String> getRentalStatusCandidates(Connection conn, String statusCol, boolean renting) {
        Set<String> ordered = new LinkedHashSet<>();
        List<String> constraintLiterals = extractConstraintLiterals(conn, "Rentals", statusCol);
        List<String> existingRows = getExistingStatuses(conn, statusCol);

        List<String> preferred = renting
                ? List.of("Đang thuê", "ACTIVE", "RENTED", "OPEN", "PENDING", "BOOKED", "IN_RENT", "IN RENT")
                : List.of("Đã trả", "RETURNED", "COMPLETED", "CLOSED", "DONE", "FINISHED");

        // 1. Ưu tiên chuỗi xuất hiện trong CHECK constraint khớp nhóm thuê/trả
        for (String lit : constraintLiterals) {
            String lower = lit.toLowerCase(Locale.ROOT);
            boolean looksClosed = lower.contains("trả") || lower.contains("return")
                    || lower.contains("complet") || lower.contains("close")
                    || lower.contains("cancel") || lower.contains("done") || lower.contains("finish");
            if (renting ? !looksClosed : looksClosed) {
                ordered.add(lit);
            }
        }

        // 2. Thêm các giá trị đang có trong bảng Rentals (nếu khớp nhóm)
        for (String val : existingRows) {
            String lower = val.toLowerCase(Locale.ROOT);
            boolean looksClosed = lower.contains("trả") || lower.contains("return")
                    || lower.contains("complet") || lower.contains("close")
                    || lower.contains("cancel") || lower.contains("done") || lower.contains("finish");
            if (renting ? !looksClosed : looksClosed) {
                ordered.add(val);
            }
        }

        // 3. Thêm mọi literal còn lại trong CHECK constraint (phòng trường hợp đặt tên riêng)
        ordered.addAll(constraintLiterals);

        // 4. Dự phòng các từ khóa phổ biến
        ordered.addAll(preferred);

        return new ArrayList<>(ordered);
    }

    // Bóc toàn bộ chuỗi literal nằm trong CHECK constraint của dbo.Rentals.<statusCol>
    private List<String> extractConstraintLiterals(Connection conn, String tableName, String columnName) {
        String sql = """
                SELECT cc.definition
                FROM sys.check_constraints cc
                INNER JOIN sys.columns c
                    ON cc.parent_object_id = c.object_id
                   AND cc.parent_column_id = c.column_id
                WHERE OBJECT_SCHEMA_NAME(cc.parent_object_id) = 'dbo'
                  AND OBJECT_NAME(cc.parent_object_id) = ?
                  AND c.name = ?
                """;
        Set<String> literals = new LinkedHashSet<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, tableName);
            ps.setString(2, columnName);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String def = rs.getString("definition");
                    if (def != null) {
                        Matcher m = SQL_STRING_LITERAL.matcher(def);
                        while (m.find()) {
                            literals.add(m.group(1));
                        }
                    }
                }
            }
        } catch (SQLException ignored) {
            // Bỏ qua nếu không có quyền đọc sys.check_constraints
        }
        return new ArrayList<>(literals);
    }

    // Đọc các giá trị status đã từng được lưu trong dbo.Rentals
    private List<String> getExistingStatuses(Connection conn, String statusCol) {
        List<String> values = new ArrayList<>();
        String sql = "SELECT DISTINCT " + statusCol + " FROM dbo.Rentals WHERE " + statusCol + " IS NOT NULL";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String v = rs.getString(1);
                if (v != null && !v.isBlank()) {
                    values.add(v.trim());
                }
            }
        } catch (SQLException ignored) {
            // Bỏ qua nếu bảng đang trống hoặc lệch tên cột
        }
        return values;
    }

    // ================= HỖ TRỢ DÒ SCHEMA SQL SERVER =================
    // Kiểm tra View/Bảng có tồn tại hay không
    private boolean hasObject(String objectName) {
        String sql = "SELECT OBJECT_ID(?)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, objectName);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getObject(1) != null;
            }
        } catch (SQLException e) {
            return false;
        }
    }

    // Trả về bản đồ [tên_cột_lowercase -> tên_cột_thật_trong_DB]
    private Map<String, String> getTableColumnsMap(Connection conn, String tableName) throws SQLException {
        Map<String, String> map = new LinkedHashMap<>();
        String sql = """
                SELECT COLUMN_NAME
                FROM INFORMATION_SCHEMA.COLUMNS
                WHERE TABLE_SCHEMA = 'dbo' AND TABLE_NAME = ?
                """;

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, tableName);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String realName = rs.getString("COLUMN_NAME");
                    map.put(realName.toLowerCase(Locale.ROOT), realName);
                }
            }
        }
        return map;
    }

    // Dò cột bắt buộc; nếu không có thì báo rõ danh sách cột thật của bảng
    private String detectColumn(Connection conn, String tableName, String... candidates) throws SQLException {
        Map<String, String> cols = getTableColumnsMap(conn, tableName);
        for (String c : candidates) {
            String real = cols.get(c.toLowerCase(Locale.ROOT));
            if (real != null) {
                return real;
            }
        }
        throw new SQLException("Không tìm thấy cột phù hợp cho bảng dbo." + tableName
                + ". Các cột hiện có: " + cols.values());
    }

    // Dò cột tùy chọn (trả về null nếu bảng không có cột đó)
    private String detectColumnOptional(Connection conn, String tableName, String... candidates) throws SQLException {
        Map<String, String> cols = getTableColumnsMap(conn, tableName);
        for (String c : candidates) {
            String real = cols.get(c.toLowerCase(Locale.ROOT));
            if (real != null) {
                return real;
            }
        }
        return null;
    }

    // Thu thập tên cột của ResultSet (chữ thường để so sánh)
    private Set<String> getColumnNames(ResultSetMetaData meta) throws SQLException {
        Set<String> cols = new HashSet<>();
        for (int i = 1; i <= meta.getColumnCount(); i++) {
            cols.add(meta.getColumnLabel(i).toLowerCase(Locale.ROOT));
        }
        return cols;
    }

    private String getStringAny(ResultSet rs, Set<String> cols, String... names) throws SQLException {
        for (String n : names) {
            if (cols.contains(n.toLowerCase(Locale.ROOT))) {
                String val = rs.getString(n);
                return val != null ? val : "";
            }
        }
        return "";
    }

    private double getDoubleAny(ResultSet rs, Set<String> cols, String... names) throws SQLException {
        for (String n : names) {
            if (cols.contains(n.toLowerCase(Locale.ROOT))) {
                return rs.getDouble(n);
            }
        }
        return 0.0;
    }

    private boolean getBooleanAny(ResultSet rs, Set<String> cols, String... names) throws SQLException {
        for (String n : names) {
            if (cols.contains(n.toLowerCase(Locale.ROOT))) {
                return rs.getBoolean(n);
            }
        }
        return true;
    }

    private int getIntAny(ResultSet rs, Set<String> cols, String... names) throws SQLException {
        for (String n : names) {
            if (cols.contains(n.toLowerCase(Locale.ROOT))) {
                return rs.getInt(n);
            }
        }
        return 0;
    }
}