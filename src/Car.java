/**
 * Ô tô: kế thừa Vehicle.
 */
public class Car extends Vehicle {
    private int numberOfSeats;      // số ghế ngồi

    public Car(String id, String brand, double rentalPrice, int numberOfSeats) {
        super(id, brand, rentalPrice);
        // Quy tắc 5: số ghế phải > 0
        if (numberOfSeats <= 0) {
            throw new IllegalArgumentException("So ghe o to phai lon hon 0!");
        }
        this.numberOfSeats = numberOfSeats;
    }

    public int getNumberOfSeats() { return numberOfSeats; }

    // Ô tô: cộng thêm phụ phí 10%
    @Override
    public double calculateRentalCost(int days) {
        return super.calculateRentalCost(days) * 1.10;
    }

    @Override
    public void displayInfo() {
        System.out.println("Loai xe: O to");
        super.displayInfo();
        System.out.println("So ghe: " + numberOfSeats);
    }
}
