package in.maitraautomobiles.store.vehicle;

import java.math.BigDecimal;
import java.util.List;

/** Every vehicle is electric. Money is in whole rupees. The last four specifications are null when they are not known. */
public record Vehicle(long id, String name, String brand, String tagline, String category, int modelYear,
                      int kmDriven, String colour, String description, long price, long deposit,
                      int stock, List<Long> imageIds, Integer rangeKm, Integer topSpeed, BigDecimal batteryKwh,
                      BigDecimal chargeHours) {
    /** Gives the brand and the model together. */
    public String fullName() {
        return brand + " " + name;
    }
}
