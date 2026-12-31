package in.maitraautomobiles.store.vehicle;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * Ola scooters and bikes to start with, ten in all, with Ola's own photos. The prices and figures come from Ola's website
 * and Indian motoring sites in December 2026. They do not always agree, so check each one before launch. The live store
 * starts without these.
 */
@Component
@ConditionalOnProperty("app.seed-samples")
class SampleVehicles implements ApplicationRunner {
    private static final long DEPOSIT = 5000;
    private static final String SCOOTER = "SCOOTER";
    private static final String BIKE = "MOTORCYCLE";

    private record Sample(VehicleInput vehicle, String photo) {}

    private final VehicleRepository repository;
    private final VehicleService vehicles;
    private final PhotoService photos;

    SampleVehicles(VehicleRepository repository, VehicleService vehicles, PhotoService photos) {
        this.repository = repository;
        this.vehicles = vehicles;
        this.photos = photos;
    }

    /**
     * Each one is added once, so a sample that an admin has changed or deleted does not come back. Calls
     * VehicleRepository.findOldSamples, VehicleService.delete, samples, VehicleRepository.everHad,
     * VehicleService.create and PhotoService.add.
     */
    @Override
    public void run(ApplicationArguments args) throws IOException {
        repository.findOldSamples().forEach(vehicles::delete);
        for (Sample sample : samples()) {
            if (!repository.everHad(sample.vehicle().brand(), sample.vehicle().name())) {
                long id = vehicles.create(sample.vehicle()).id();
                photos.add(id, new ClassPathResource("samples/" + sample.photo()).getContentAsByteArray());
            }
        }
    }

    /** Lists the ten samples. Calls sample. */
    private static List<Sample> samples() {
        return List.of(
                sample(SCOOTER, "S1 X+ 4 kWh", "Everyday rides, long range", 110000, "Passion red", 242, 125, "4", 5, "s1-x-plus-red",
                        "The S1 X+ with the 4 kWh battery. It has a front disc brake with combined braking."),
                sample(SCOOTER, "S1 X+ 5.2 kWh", "More battery, fewer stops", 129999, "Midnight blue", 320, 125, "5.2", 4, "s1-x-plus-blue",
                        "The S1 X+ with the larger 5.2 kWh battery and a front disc brake with combined braking."),
                sample(SCOOTER, "S1 Pro 3 kWh", "The Pro for the city", 130000, "Stellar blue", 176, 117, "3", 4, "s1-pro-blue",
                        "The S1 Pro with the 3 kWh battery, for people who ride mostly in town."),
                sample(SCOOTER, "S1 Pro 4 kWh", "Quick, quiet and roomy", 143999, "Silver", 242, 125, "4", 3, "s1-pro-silver",
                        "An 11 kW motor, 34 litres of boot space and disc brakes on both wheels. Charges at home from 0 to 80% in 4 hours 50 minutes."),
                sample(SCOOTER, "S1 Pro+ 4 kWh", "More power, with ABS", 153499, "Passion red", 242, 128, "4", 3, "s1-pro-plus-red",
                        "A 13 kW motor, 34 litres of boot space and disc brakes with ABS on both wheels. Charges at home from 0 to 80% in 4 hours 50 minutes."),
                sample(SCOOTER, "S1 Pro+ 5.2 kWh", "Our quickest scooter, with the longest range", 170499, "Passion red", 320, 130, "5.2", 2, "s1-pro-plus-studio",
                        "A 13 kW motor, 34 litres of boot space and disc brakes with ABS on both wheels. Charges at home from 0 to 80% in 4 hours 30 minutes."),
                sample(BIKE, "Roadster X 2.5 kWh", "A light bike for daily rides", 105280, "Black", 140, 105, "2.5", 4, "roadster-x-black",
                        "The Roadster X with the 2.5 kWh battery, for short daily trips."),
                sample(BIKE, "Roadster X 4.5 kWh", "Town and highway on one charge", 130000, "Silver", 252, 118, "4.5", 3, "roadster-x-silver",
                        "The Roadster X with the largest battery you can choose for it."),
                sample(BIKE, "Roadster X+ 4.5 kWh", "An 11 kW motor and a front disc", 138999, "White and red", 252, 125, "4.5", 3, "roadster-x-plus-white",
                        "The stronger Roadster, with an 11 kW motor, a front disc brake and brake by wire."),
                sample(BIKE, "Roadster X+ 9.1 kWh", "Up to 500 km on one charge", 154999, "White and red", 500, 125, "9.1", 2, "roadster-x-plus-night",
                        "The Roadster X+ with the 9.1 kWh battery, an 11 kW motor, a front disc brake and brake by wire."));
    }

    /** Makes one sample. Everything that all of them share is filled in here. */
    private static Sample sample(String category, String name, String tagline, long price, String colour, int rangeKm,
                                 int topSpeed, String batteryKwh, int stock, String photo, String description) {
        return new Sample(new VehicleInput(name, "Ola", tagline, category, 2026, 0, colour,
                description + " Range is the claimed IDC figure. This is a sample listing, so please confirm the price with us.",
                price, DEPOSIT, stock, rangeKm, topSpeed, new BigDecimal(batteryKwh), null), photo + ".webp");
    }
}
