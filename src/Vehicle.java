
public class Vehicle {
    private final String id;        // mã phương tiện,ko dc thay doi khi khoi tao
    private String brand;           // thương hiệu
    private double rentalPrice;     // giá thuê mỗi ngày
    private boolean isAvailable;// trạng thái
    // Dùng khi khôi phục trạng thái từ database
    void setAvailable(boolean available) {
        this.isAvailable = available;
    }
    // Constructor: giá thuê phải > 0
    public Vehicle(String id, String brand, double rentalPrice) {
        if (rentalPrice <= 0) {
            throw new IllegalArgumentException("Gia thue moi ngay phai lon hon 0!");
        }
        this.id = id;
        this.brand = brand;
        this.rentalPrice = rentalPrice;
        this.isAvailable = true;
    }

    // Quy tắc 6: chỉ có getter cho id, không có setter
    public String getId() { return id; }
    public String getBrand() { return brand; }
    public double getRentalPrice() { return rentalPrice; }
    public boolean isAvailable() { return isAvailable; }

    // Tính tổng tiền thuê theo số ngày (quy tắc 2: số ngày phải > 0)
    public double calculateRentalCost(int days) {
        if (days <= 0) {
            throw new IllegalArgumentException("So ngay thue phai la so nguyen duong!");
        }
        return rentalPrice * days;
    }

    // Cho thuê (quy tắc 3: không được thuê xe đang được thuê)
    public void rent() {
        if (!isAvailable) {
            throw new IllegalStateException("Xe da duoc thue!");
        }
        isAvailable = false;
    }

    // Trả xe (quy tắc 4: không được trả xe chưa được thuê)
    public void returnVehicle() {
        if (isAvailable) {
            throw new IllegalStateException("Xe chua duoc thue!");
        }
        isAvailable = true;
    }

    // Hiển thị thông tin phương tiện
    public void displayInfo() {
        System.out.println("Ma xe: " + id);
        System.out.println("Hang xe: " + brand);
        System.out.printf("Gia thue: %.0f VND/ngay%n", rentalPrice);
        System.out.println("Trang thai: " + (isAvailable ? "Con trong" : "Dang duoc thue"));
    }
}
