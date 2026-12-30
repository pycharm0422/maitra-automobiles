package in.maitraautomobiles.store.vehicle;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Made-up electric scooters and bikes to start with, ten in all. Replace them in the admin dashboard. */
@Component
@ConditionalOnProperty("app.seed-samples")
class SampleVehicles implements ApplicationRunner {
    private static final long DEPOSIT = 5000;
    private static final String SCOOTER = "SCOOTER";
    private static final String BIKE = "MOTORCYCLE";

    private final VehicleRepository repository;
    private final VehicleService vehicles;

    SampleVehicles(VehicleRepository repository, VehicleService vehicles) {
        this.repository = repository;
        this.vehicles = vehicles;
    }

    /** Each type is added on its own, so a store that already has scooters still gets the bikes. */
    @Override
    public void run(ApplicationArguments args) {
        addIfNone(SCOOTER, scooters());
        addIfNone(BIKE, bikes());
    }

    private void addIfNone(String category, List<VehicleInput> samples) {
        if (!repository.everHad(category)) {
            samples.forEach(vehicles::create);
        }
    }

    private static List<VehicleInput> scooters() {
        return List.of(
                sample(SCOOTER, "Volt Lite", "Light, simple and easy to park", 105000, "Mint green", 85, 55, "2.2", "4.0", 5,
                        "A light first scooter for short city trips, with a removable battery you can charge indoors."),
                sample(SCOOTER, "Glide City", "Comfort for every day", 119000, "Pearl white", 110, 65, "2.9", "5.0", 4,
                        "A comfortable daily scooter with a wide seat and 28 litres of storage under it."),
                sample(SCOOTER, "Glide Connect", "Maps and calls on the dash", 137000, "Racing red", 125, 75, "3.2", "5.5", 3,
                        "Adds a touchscreen, maps, phone alerts and a find-my-scooter feature."),
                sample(SCOOTER, "Metro S", "Quick in traffic", 146000, "Midnight blue", 135, 80, "3.4", "4.5", 3,
                        "Three ride modes, reverse assist and a front disc brake."),
                sample(SCOOTER, "Bolt R", "Our sporty scooter", 174000, "Sunset orange", 150, 95, "4.0", "4.5", 2,
                        "Fast charging, traction control and disc brakes on both wheels."),
                sample(SCOOTER, "Bolt Max", "The longest range we offer", 210000, "Graphite grey", 210, 115, "5.5", "6.0", 1,
                        "The top model, with the highest speed of our scooters and dual-channel ABS."));
    }

    private static List<VehicleInput> bikes() {
        return List.of(
                sample(BIKE, "Street 100", "A daily bike without fuel bills", 112000, "Silver", 120, 80, "2.8", "4.0", 4,
                        "An upright commuter bike with a long seat, a disc brake and three ride modes."),
                sample(BIKE, "Street 150", "More range for longer roads", 142000, "Racing red", 170, 95, "4.0", "5.0", 3,
                        "The Street 100 with a larger battery, a digital dash and combined braking."),
                sample(BIKE, "Ridge X", "Ready for rough roads", 178000, "Sunset orange", 180, 105, "4.6", "5.5", 2,
                        "Longer suspension, wide bars and strong grip for broken roads and hill routes."),
                sample(BIKE, "Ridge X Pro", "Our quickest bike", 208000, "Midnight blue", 220, 125, "6.0", "6.5", 1,
                        "Dual-channel ABS, cruise control, fast charging and a full-colour screen."));
    }

    private static VehicleInput sample(String category, String name, String tagline, long price, String colour, int rangeKm,
                                       int topSpeed, String batteryKwh, String chargeHours, int stock, String description) {
        return new VehicleInput(name, "Sample", tagline, category, "ELECTRIC", "AUTOMATIC", 2026, 0, colour,
                "Sample listing. " + description, price, DEPOSIT, stock, rangeKm, topSpeed,
                new BigDecimal(batteryKwh), new BigDecimal(chargeHours));
    }
}
