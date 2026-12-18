    import java.util.InputMismatchException;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);

        // Yêu cầu 7: dùng mảng Vehicle[] để quản lý và thể hiện tính đa hình
        Vehicle[] vehicles;

        // Yêu cầu 1: tạo ít nhất 2 Car và 2 Motorbike
        try {
            vehicles = new Vehicle[] {
                new Car("C01", "Toyota", 500000, 5),
                new Car("C02", "VF9", 700000, 7),
                new Motorbike("M01", "EXCITER", 100000, 150),
                new Motorbike("M02", "WINNERX", 150000, 155)
            };
        } catch (IllegalArgumentException e) {
            System.out.println("Loi khoi tao: " + e.getMessage());
            return;
        }

        // Yêu cầu 2: hiển thị thông tin tất cả phương tiện
        System.out.println("      DANH SACH PHUONG TIEN      ");
        for (Vehicle v : vehicles) {
            v.displayInfo();
            System.out.println();
        }

        // Yêu cầu 3: tính tổng tiền thuê cho từng phương tiện theo số ngày nhập vào
        int days;
        try {
            System.out.print("Nhap so ngay thue: ");
            days = sc.nextInt();
        } catch (InputMismatchException e) {
            System.out.println("So ngay thue phai la so nguyen!");
            return;
        }

        System.out.println();
        System.out.println("===== TONG TIEN THUE =====");
        for (Vehicle v : vehicles) {
            try {
                System.out.printf("%s (%s): %.0f VND%n",
                        v.getId(), v.getBrand(), v.calculateRentalCost(days));
            } catch (IllegalArgumentException e) {
                System.out.println(v.getId() + ": " + e.getMessage());
            }
        }

        // Yêu cầu 4: thực hiện thuê một phương tiện
        System.out.println();
        System.out.println("Thue xe " + vehicles[0].getId() + ":");
        try {
            vehicles[0].rent();
            System.out.println("Thue xe thanh cong!");
        } catch (IllegalStateException e) {
            System.out.println(e.getMessage());
        }

        // Yêu cầu 5: thử thuê lại phương tiện đó để kiểm tra điều kiện
        System.out.println();
        System.out.println("Thue xe lan 2:");
        try {
            vehicles[0].rent();
            System.out.println("Thue xe thanh cong!");
        } catch (IllegalStateException e) {
            System.out.println(e.getMessage());
        }

        // Yêu cầu 6: thực hiện trả phương tiện
        System.out.println();
        System.out.println("Tra xe:");
        try {
            vehicles[0].returnVehicle();
            System.out.println("Tra xe thanh cong!");
        } catch (IllegalStateException e) {
            System.out.println(e.getMessage());
        }

        // Kiểm tra thêm: trả xe chưa được thuê (quy tắc 4)
        System.out.println();
        System.out.println("Tra xe lan 2 (xe chua duoc thue):");
        try {
            vehicles[0].returnVehicle();
            System.out.println("Tra xe thanh cong!");
        } catch (IllegalStateException e) {
            System.out.println(e.getMessage());
        }

        sc.close();
    }
}
