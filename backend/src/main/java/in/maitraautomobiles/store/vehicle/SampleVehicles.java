package in.maitraautomobiles.store.vehicle;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Ten made-up electric scooters to start with. Replace them in the admin dashboard. */
@Component
@ConditionalOnProperty("app.seed-samples")
class SampleVehicles implements ApplicationRunner {
    private static final long DEPOSIT = 5000;

    private final VehicleRepository repository;
    private final VehicleService vehicles;

    SampleVehicles(VehicleRepository repository, VehicleService vehicles) {
        this.repository = repository;
        this.vehicles = vehicles;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (repository.isEmpty()) {
            samples().forEach(vehicles::create);
        }
    }

    private static List<VehicleInput> samples() {
        return List.of(
                scooter("Volt Lite", 105000, "Pearl white", 85, 55, "2.2", "4.0", 5,
                        "A light first scooter for short city trips, with a removable battery you can charge indoors."),
                scooter("Volt Lite Plus", 112000, "Sky blue", 100, 60, "2.5", "4.5", 4,
                        "The Volt Lite with a bigger battery, a digital display and a USB charging port."),
                scooter("Glide City", 119000, "Mint green", 110, 65, "2.9", "5.0", 4,
                        "A comfortable daily scooter with a wide seat and 28 litres of storage under it."),
                scooter("Glide Family", 128000, "Bronze", 120, 70, "3.0", "5.0", 3,
                        "A long seat, a flat floorboard and a backrest for two riders and shopping."),
                scooter("Glide Connect", 137000, "Silver", 125, 75, "3.2", "5.5", 3,
                        "Adds a touchscreen, maps, phone alerts and a find-my-scooter feature."),
                scooter("Metro S", 146000, "Matte black", 135, 80, "3.4", "4.5", 3,
                        "Quick in traffic, with three ride modes, reverse assist and a front disc brake."),
                scooter("Metro S Long Range", 159000, "Graphite grey", 165, 80, "4.0", "6.0", 2,
                        "The Metro S with a larger battery for riders who cover longer distances each day."),
                scooter("Bolt R", 174000, "Racing red", 150, 95, "4.0", "4.5", 2,
                        "A sporty scooter with fast charging, traction control and disc brakes on both wheels."),
                scooter("Bolt R Pro", 192000, "Sunset orange", 180, 105, "4.8", "5.5", 2,
                        "Longer range, cruise control, hill hold and a 7-inch touchscreen."),
                scooter("Bolt Max", 210000, "Midnight blue", 210, 115, "5.5", "6.0", 1,
                        "The top model, with the longest range, the highest speed and dual-channel ABS."));
    }

    private static VehicleInput scooter(String name, long price, String colour, int rangeKm, int topSpeed,
                                        String batteryKwh, String chargeHours, int stock, String description) {
        return new VehicleInput(name, "Sample", "SCOOTER", "ELECTRIC", "AUTOMATIC", 2026, 0, colour,
                "Sample listing. " + description, price, DEPOSIT, stock, rangeKm, topSpeed,
                new BigDecimal(batteryKwh), new BigDecimal(chargeHours));
    }
}
