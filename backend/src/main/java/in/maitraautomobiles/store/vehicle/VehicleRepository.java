package in.maitraautomobiles.store.vehicle;

import java.sql.Types;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class VehicleRepository {
    private static final String SELECT = """
            select v.*, array(select i.id from vehicle_images i where i.vehicle_id = v.id order by i.id) as image_ids
            from vehicles v where v.deleted_at is null""";

    private static final RowMapper<Vehicle> MAPPER = (rs, n) -> new Vehicle(
            rs.getLong("id"), rs.getString("name"), rs.getString("brand"), rs.getString("tagline"),
            rs.getString("category"), rs.getInt("model_year"), rs.getInt("km_driven"),
            rs.getString("colour"), rs.getString("description"), rs.getLong("price"), rs.getLong("deposit"),
            rs.getInt("stock"), Arrays.asList((Long[]) rs.getArray("image_ids").getArray()),
            rs.getObject("range_km", Integer.class), rs.getObject("top_speed", Integer.class),
            rs.getBigDecimal("battery_kwh"), rs.getBigDecimal("charge_hours"));

    private final JdbcClient db;

    VehicleRepository(JdbcClient db) {
        this.db = db;
    }

    /** Reads every vehicle on sale, with sold-out ones last. */
    List<Vehicle> findAll() {
        return db.sql(SELECT + " order by v.stock = 0, v.id").query(MAPPER).list();
    }

    /** Reads one vehicle. Empty when it does not exist or was deleted. */
    Optional<Vehicle> find(long id) {
        return db.sql(SELECT + " and v.id = ?").param(id).query(MAPPER).optional();
    }

    /** Reads the vehicles in a customer's cart. */
    List<Vehicle> findInCart(long userId) {
        return db.sql(SELECT + " and v.id in (select vehicle_id from cart_items where user_id = ?) order by v.id")
                .param(userId).query(MAPPER).list();
    }

    /** Also counts deleted ones, so samples that an admin deleted do not come back. */
    boolean everHad(String brand, String name) {
        return db.sql("select exists (select 1 from vehicles where brand = ? and name = ?)").params(brand, name)
                .query(Boolean.class).single();
    }

    /** The made-up vehicles of earlier versions, which no admin has taken over. */
    List<Long> findOldSamples() {
        return db.sql("select id from vehicles where brand = 'Sample' and description like 'Sample listing.%' and deleted_at is null")
                .query(Long.class).list();
    }

    /** Stores a new vehicle. Returns its id. Calls bind. */
    long insert(VehicleInput in) {
        return bind(db.sql("""
                insert into vehicles (name, brand, tagline, category, model_year, km_driven, colour,
                                      description, price, deposit, stock, range_km, top_speed, battery_kwh, charge_hours)
                values (:name, :brand, :tagline, :category, :modelYear, :kmDriven, :colour,
                        :description, :price, :deposit, :stock, :rangeKm, :topSpeed, :batteryKwh, :chargeHours)
                returning id"""), in).query(Long.class).single();
    }

    /** Stores the changes to a vehicle. Returns false when it does not exist. Calls bind. */
    boolean update(long id, VehicleInput in) {
        return bind(db.sql("""
                update vehicles set name = :name, brand = :brand, tagline = :tagline, category = :category,
                  model_year = :modelYear, km_driven = :kmDriven, colour = :colour,
                  description = :description, price = :price, deposit = :deposit, stock = :stock,
                  range_km = :rangeKm, top_speed = :topSpeed, battery_kwh = :batteryKwh, charge_hours = :chargeHours,
                  updated_at = now()
                where id = :id and deleted_at is null"""), in).param("id", id).update() == 1;
    }

    /** Hides the vehicle. Its row stays, because past bookings point to it. */
    boolean hide(long id) {
        db.sql("delete from cart_items where vehicle_id = ?").param(id).update();
        return db.sql("update vehicles set deleted_at = now() where id = ? and deleted_at is null").param(id).update() == 1;
    }

    /** Fills in the values that adding and changing a vehicle have in common. Calls trimmed. */
    private static JdbcClient.StatementSpec bind(JdbcClient.StatementSpec sql, VehicleInput in) {
        return sql.param("name", in.name().trim()).param("brand", in.brand().trim()).param("tagline", trimmed(in.tagline()))
                .param("category", in.category()).param("modelYear", in.modelYear())
                .param("kmDriven", in.kmDriven()).param("colour", trimmed(in.colour()))
                .param("description", trimmed(in.description())).param("price", in.price())
                .param("deposit", in.deposit()).param("stock", in.stock())
                .param("rangeKm", in.rangeKm(), Types.INTEGER).param("topSpeed", in.topSpeed(), Types.INTEGER)
                .param("batteryKwh", in.batteryKwh(), Types.NUMERIC)
                .param("chargeHours", in.chargeHours(), Types.NUMERIC);
    }

    /** Takes away the spaces around a text, and gives an empty text for null. */
    private static String trimmed(String s) {
        return s == null ? "" : s.trim();
    }
}
