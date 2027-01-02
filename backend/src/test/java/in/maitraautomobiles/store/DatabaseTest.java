package in.maitraautomobiles.store;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/** For components whose whole job is SQL. Each test starts with empty tables in a real PostgreSQL and is undone afterwards. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:postgresql://${DB_HOST:localhost}:${DB_PORT:5432}/${TEST_DB_NAME:maitra_test}",
        "app.secret=test-secret-test-secret-test-secret-1234", "app.seed-samples=false",
        // No queue and no timetable, so the tests see each email at once and get only those that they cause.
        "app.rabbitmq-url=", "app.daily-report-cron=-"})
@ActiveProfiles("test")
@Transactional
public abstract class DatabaseTest {
    @Autowired protected JdbcClient db;

    /** Empties the tables, inside the transaction that is undone after the test. */
    @BeforeEach
    void emptyTables() {
        db.sql("truncate users, login_codes, password_attempts, vehicles, bookings, payments, enquiries, store_settings, daily_reports restart identity cascade").update();
    }

    /** Runs a change that a test needs, such as moving a time into the past. */
    protected void change(String sql) {
        db.sql(sql).update();
    }

    /** Reads one number. */
    protected long number(String sql) {
        return db.sql(sql).query(Long.class).single();
    }

    /** Adds a customer and gives their id. */
    protected long addUser(String email, String phone) {
        return db.sql("insert into users (email, phone, name) values (?, ?, 'Asha') returning id").params(email, phone)
                .query(Long.class).single();
    }

    /** Adds a scooter of 1,05,000 rupees and gives its id. */
    protected long addVehicle(String name, int stock) {
        return db.sql("""
                insert into vehicles (name, brand, category, model_year, price, deposit, stock)
                values (?, 'Ola', 'SCOOTER', 2026, 105000, 5000, ?) returning id""").params(name, stock).query(Long.class).single();
    }
}
