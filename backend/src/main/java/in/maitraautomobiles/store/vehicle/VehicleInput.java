package in.maitraautomobiles.store.vehicle;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

record VehicleInput(
        @NotBlank(message = "Enter the vehicle name.") @Size(max = 120, message = "The name is too long.") String name,
        @NotBlank(message = "Enter the brand.") @Size(max = 60, message = "The brand is too long.") String brand,
        @Size(max = 80, message = "The tagline is too long.") String tagline,
        @NotBlank(message = "Choose a type.") @Pattern(regexp = "SCOOTER|MOTORCYCLE", message = "Choose a type.") String category,
        @NotBlank(message = "Choose a fuel.") @Pattern(regexp = "PETROL|DIESEL|CNG|ELECTRIC|HYBRID", message = "Choose a fuel.") String fuel,
        @NotBlank(message = "Choose a gearbox.") @Pattern(regexp = "MANUAL|AUTOMATIC", message = "Choose a gearbox.") String transmission,
        @Min(value = 1950, message = "Check the year.") @Max(value = 2100, message = "Check the year.") int modelYear,
        @Min(value = 0, message = "Kilometres cannot be negative.") int kmDriven,
        @Size(max = 60, message = "The colour is too long.") String colour,
        @Size(max = 5000, message = "The description is too long.") String description,
        @Min(value = 1, message = "Enter the price.") long price,
        @Min(value = 1, message = "Enter the booking deposit.") long deposit,
        @Min(value = 0, message = "Stock cannot be negative.") int stock,
        @Positive(message = "Check the range.") Integer rangeKm,
        @Positive(message = "Check the top speed.") Integer topSpeed,
        @Positive(message = "Check the battery size.") @DecimalMax(value = "999", message = "Check the battery size.") BigDecimal batteryKwh,
        @Positive(message = "Check the charging time.") @DecimalMax(value = "99", message = "Check the charging time.") BigDecimal chargeHours) {

    @AssertTrue(message = "The booking deposit cannot be more than the price.")
    boolean isDepositWithinPrice() {
        return deposit <= price;
    }
}
