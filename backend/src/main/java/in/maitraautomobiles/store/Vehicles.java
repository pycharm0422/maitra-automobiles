package in.maitraautomobiles.store;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Arrays;
import java.util.List;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
class Vehicles {
    record Vehicle(long id, String name, String brand, String category, String fuel, String transmission,
                   int modelYear, int kmDriven, String colour, String description, long price, long deposit,
                   int stock, List<Long> imageIds) {}

    record VehicleInput(
            @NotBlank(message = "Enter the vehicle name.") @Size(max = 120, message = "The name is too long.") String name,
            @NotBlank(message = "Enter the brand.") @Size(max = 60, message = "The brand is too long.") String brand,
            @NotBlank @Pattern(regexp = "HATCHBACK|SEDAN|SUV|MPV|MOTORCYCLE|SCOOTER|COMMERCIAL", message = "Choose a type.") String category,
            @NotBlank @Pattern(regexp = "PETROL|DIESEL|CNG|ELECTRIC|HYBRID", message = "Choose a fuel.") String fuel,
            @NotBlank @Pattern(regexp = "MANUAL|AUTOMATIC", message = "Choose a gearbox.") String transmission,
            @Min(value = 1950, message = "Check the year.") @Max(value = 2100, message = "Check the year.") int modelYear,
            @Min(value = 0, message = "Kilometres cannot be negative.") int kmDriven,
            @Size(max = 60, message = "The colour is too long.") String colour,
            @Size(max = 5000, message = "The description is too long.") String description,
            @Min(value = 1, message = "Enter the price.") long price,
            @Min(value = 1, message = "Enter the booking deposit.") long deposit,
            @Min(value = 0, message = "Stock cannot be negative.") int stock) {}

    record Image(String contentType, byte[] data) {}

    private static final String SELECT = """
            select v.*, array(select i.id from vehicle_images i where i.vehicle_id = v.id order by i.id) as image_ids
            from vehicles v where v.deleted_at is null""";

    static final RowMapper<Vehicle> MAPPER = (rs, n) -> new Vehicle(
            rs.getLong("id"), rs.getString("name"), rs.getString("brand"), rs.getString("category"),
            rs.getString("fuel"), rs.getString("transmission"), rs.getInt("model_year"), rs.getInt("km_driven"),
            rs.getString("colour"), rs.getString("description"), rs.getLong("price"), rs.getLong("deposit"),
            rs.getInt("stock"), Arrays.asList((Long[]) rs.getArray("image_ids").getArray()));

    private final JdbcClient db;

    Vehicles(JdbcClient db) {
        this.db = db;
    }

    List<Vehicle> all() {
        return db.sql(SELECT + " order by v.stock = 0, v.id").query(MAPPER).list();
    }

    Vehicle get(long id) {
        return db.sql(SELECT + " and v.id = ?").param(id).query(MAPPER).optional()
                .orElseThrow(() -> ApiException.notFound("This vehicle"));
    }

    List<Vehicle> inCart(long userId) {
        return db.sql(SELECT + " and v.id in (select vehicle_id from cart_items where user_id = ?) order by v.id")
                .param(userId).query(MAPPER).list();
    }

    @Transactional
    Vehicle create(VehicleInput in) {
        checkDeposit(in);
        long id = bind(db.sql("""
                insert into vehicles (name, brand, category, fuel, transmission, model_year, km_driven, colour,
                                      description, price, deposit, stock)
                values (:name, :brand, :category, :fuel, :transmission, :modelYear, :kmDriven, :colour,
                        :description, :price, :deposit, :stock) returning id"""), in)
                .query(Long.class).single();
        return get(id);
    }

    @Transactional
    Vehicle update(long id, VehicleInput in) {
        checkDeposit(in);
        int changed = bind(db.sql("""
                update vehicles set name = :name, brand = :brand, category = :category, fuel = :fuel,
                  transmission = :transmission, model_year = :modelYear, km_driven = :kmDriven, colour = :colour,
                  description = :description, price = :price, deposit = :deposit, stock = :stock, updated_at = now()
                where id = :id and deleted_at is null"""), in).param("id", id).update();
        if (changed == 0) {
            throw ApiException.notFound("This vehicle");
        }
        return get(id);
    }

    /** Hides the vehicle. Its row stays, because past bookings point to it. */
    @Transactional
    void delete(long id) {
        if (db.sql("update vehicles set deleted_at = now() where id = ? and deleted_at is null").param(id).update() == 0) {
            throw ApiException.notFound("This vehicle");
        }
        db.sql("delete from cart_items where vehicle_id = ?").param(id).update();
    }

    long addImage(long vehicleId, byte[] data) {
        get(vehicleId);
        Integer photos = db.sql("select count(*) from vehicle_images where vehicle_id = ?").param(vehicleId)
                .query(Integer.class).single();
        if (photos >= 8) {
            throw ApiException.badRequest("A vehicle can have up to 8 photos.");
        }
        return db.sql("insert into vehicle_images (vehicle_id, content_type, data) values (?, ?, ?) returning id")
                .params(vehicleId, imageType(data), data).query(Long.class).single();
    }

    void deleteImage(long vehicleId, long imageId) {
        db.sql("delete from vehicle_images where id = ? and vehicle_id = ?").params(imageId, vehicleId).update();
    }

    Image image(long id) {
        return db.sql("select content_type, data from vehicle_images where id = ?").param(id)
                .query((rs, n) -> new Image(rs.getString(1), rs.getBytes(2))).optional()
                .orElseThrow(() -> ApiException.notFound("This photo"));
    }

    /** Trusts the file's own first bytes, not the type or name the browser sent. */
    private static String imageType(byte[] d) {
        if (d.length > 12) {
            if ((d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8 && (d[2] & 0xFF) == 0xFF) {
                return "image/jpeg";
            }
            if ((d[0] & 0xFF) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G') {
                return "image/png";
            }
            if (d[0] == 'R' && d[1] == 'I' && d[2] == 'F' && d[3] == 'F'
                    && d[8] == 'W' && d[9] == 'E' && d[10] == 'B' && d[11] == 'P') {
                return "image/webp";
            }
        }
        throw ApiException.badRequest("Upload a JPG, PNG or WebP photo.");
    }

    private static void checkDeposit(VehicleInput in) {
        if (in.deposit() > in.price()) {
            throw ApiException.badRequest("The booking deposit cannot be more than the price.");
        }
    }

    private static JdbcClient.StatementSpec bind(JdbcClient.StatementSpec sql, VehicleInput in) {
        return sql.param("name", in.name().trim()).param("brand", in.brand().trim()).param("category", in.category())
                .param("fuel", in.fuel()).param("transmission", in.transmission()).param("modelYear", in.modelYear())
                .param("kmDriven", in.kmDriven()).param("colour", in.colour() == null ? "" : in.colour().trim())
                .param("description", in.description() == null ? "" : in.description().trim())
                .param("price", in.price()).param("deposit", in.deposit()).param("stock", in.stock());
    }
}
