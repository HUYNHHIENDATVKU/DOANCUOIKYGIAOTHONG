
public class Motorbike extends Vehicle {
    private int engineCapacity;     // dung tích động cơ (cc)

    public Motorbike(String id, String brand, double rentalPrice, int engineCapacity) {
        super(id, brand, rentalPrice);
        // Quy tắc 5: dung tích động cơ phải > 0
        if (engineCapacity <= 0) {
            throw new IllegalArgumentException("Dung tich dong co phai lon hon 0!");
        }
        this.engineCapacity = engineCapacity;
    }

    public int getEngineCapacity() { return engineCapacity; }

    // Xe máy: giảm giá 5% nếu thuê từ 7 ngày trở lên
    @Override
    public double calculateRentalCost(int days) {
        double total = super.calculateRentalCost(days);
        if (days >= 7) {
            total *= 0.95;
        }
        return total;
    }

    @Override
    public void displayInfo() {
        System.out.println("Loai xe: Xe may");
        super.displayInfo();
        System.out.println("Dung tich dong co: " + engineCapacity + " cc");
    }
}
