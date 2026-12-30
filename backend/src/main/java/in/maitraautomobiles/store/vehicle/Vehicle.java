package in.maitraautomobiles.store.vehicle;

import java.math.BigDecimal;
import java.util.List;

/** Money is in whole rupees. The last four specifications are null when they do not apply. */
public record Vehicle(long id, String name, String brand, String tagline, String category, String fuel, String transmission,
                      int modelYear, int kmDriven, String colour, String description, long price, long deposit,
                      int stock, List<Long> imageIds, Integer rangeKm, Integer topSpeed, BigDecimal batteryKwh,
                      BigDecimal chargeHours) {
    public String fullName() {
        return brand + " " + name;
    }
}
