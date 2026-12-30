package in.maitraautomobiles.store;

import in.maitraautomobiles.store.Vehicles.VehicleInput;
import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Ten made-up vehicles to start with. Replace them in the admin dashboard. */
@Component
@ConditionalOnProperty("app.seed-samples")
class SampleVehicles implements ApplicationRunner {
    private final JdbcClient db;
    private final Vehicles vehicles;

    SampleVehicles(JdbcClient db, Vehicles vehicles) {
        this.db = db;
        this.vehicles = vehicles;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (db.sql("select count(*) from vehicles").query(Long.class).single() > 0) {
            return;
        }
        List.of(
                new VehicleInput("City Hatch 1.2", "Sample", "HATCHBACK", "PETROL", "MANUAL", 2026, 0, "Pearl white",
                        "Sample listing. A compact five-seater for daily city driving, with a touchscreen, rear camera and two airbags.", 649000, 10000, 3),
                new VehicleInput("Metro Hatch CNG", "Sample", "HATCHBACK", "CNG", "MANUAL", 2025, 0, "Silver",
                        "Sample listing. Factory-fitted CNG kit with petrol backup, for low running costs.", 725000, 10000, 2),
                new VehicleInput("Avenue Sedan 1.5", "Sample", "SEDAN", "PETROL", "AUTOMATIC", 2026, 0, "Midnight blue",
                        "Sample listing. A roomy sedan with an automatic gearbox, sunroof and six airbags.", 1245000, 15000, 2),
                new VehicleInput("Avenue Sedan Hybrid", "Sample", "SEDAN", "HYBRID", "AUTOMATIC", 2024, 18500, "Graphite grey",
                        "Sample listing. Pre-owned, one owner, with full service history.", 1390000, 15000, 1),
                new VehicleInput("Trail SUV 2.0 4x4", "Sample", "SUV", "DIESEL", "AUTOMATIC", 2026, 0, "Forest green",
                        "Sample listing. Seven seats, four-wheel drive and hill descent control.", 2185000, 25000, 2),
                new VehicleInput("Compact SUV EV", "Sample", "SUV", "ELECTRIC", "AUTOMATIC", 2026, 0, "Glacier white",
                        "Sample listing. Electric compact SUV with fast charging and connected-car features.", 1620000, 20000, 2),
                new VehicleInput("Family MPV 7-seater", "Sample", "MPV", "DIESEL", "MANUAL", 2025, 0, "Bronze",
                        "Sample listing. Three full rows, roof air vents and a flat-folding third row.", 1475000, 15000, 1),
                new VehicleInput("Street 200", "Sample", "MOTORCYCLE", "PETROL", "MANUAL", 2026, 0, "Matte black",
                        "Sample listing. A 200 cc street motorcycle with dual-channel ABS.", 168000, 5000, 5),
                new VehicleInput("Glide Electric", "Sample", "SCOOTER", "ELECTRIC", "AUTOMATIC", 2026, 0, "Mint",
                        "Sample listing. Electric scooter with a removable battery and under-seat storage.", 124000, 5000, 4),
                new VehicleInput("Cargo Mini Pickup", "Sample", "COMMERCIAL", "DIESEL", "MANUAL", 2023, 42000, "White",
                        "Sample listing. Pre-owned mini pickup for local deliveries.", 485000, 10000, 1)
        ).forEach(vehicles::create);
    }
}
