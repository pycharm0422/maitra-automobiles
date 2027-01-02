package in.maitraautomobiles.store.vehicle;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/** Each test is undone afterwards, so it leaves nothing in the database. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:postgresql://${DB_HOST:localhost}:${DB_PORT:5432}/${TEST_DB_NAME:maitra_test}",
        "app.secret=test-secret-test-secret-test-secret-1234", "app.seed-samples=false",
        "app.rabbitmq-url=", "app.daily-report-cron=-"})
@ActiveProfiles("test")
@Transactional
class SampleVehiclesTest {
    @Autowired VehicleRepository repository;
    @Autowired VehicleService vehicles;
    @Autowired PhotoService photos;
    @Autowired JdbcClient db;

    @Test
    void tenOlaVehiclesWithPhotosReplaceTheOldSamplesAndAreAddedOnce() throws Exception {
        db.sql("delete from vehicles where brand = 'Ola'").update();
        long old = insert("Sample", "Sample listing. A light first scooter.");
        long edited = insert("Sample", "Written by the dealer.");

        SampleVehicles samples = new SampleVehicles(repository, vehicles, photos);
        samples.run(null);

        assertThat(isLive(old)).isFalse();
        assertThat(isLive(edited)).isTrue();
        assertThat(count("select count(distinct vehicle_id) from vehicle_images join vehicles v on v.id = vehicle_id "
                + "where brand = 'Ola' and price between 105000 and 210000")).isEqualTo(10);

        // One that the admin deletes stays deleted when the store starts again.
        vehicles.delete(count("select min(id) from vehicles where brand = 'Ola'"));
        samples.run(null);
        assertThat(count("select count(*) from vehicles where brand = 'Ola'")).isEqualTo(10);
        assertThat(count("select count(*) from vehicles where brand = 'Ola' and deleted_at is null")).isEqualTo(9);
    }

    private long insert(String brand, String description) {
        return db.sql("insert into vehicles (name, brand, category, model_year, km_driven, colour, description, price, deposit, stock) "
                + "values ('Volt', ?, 'SCOOTER', 2026, 0, '', ?, 105000, 5000, 1) returning id")
                .params(brand, description).query(Long.class).single();
    }

    private boolean isLive(long id) {
        return db.sql("select deleted_at is null from vehicles where id = ?").param(id).query(Boolean.class).single();
    }

    private long count(String sql) {
        return db.sql(sql).query(Long.class).single();
    }
}
