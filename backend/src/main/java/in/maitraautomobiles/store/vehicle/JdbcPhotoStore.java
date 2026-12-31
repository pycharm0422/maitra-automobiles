package in.maitraautomobiles.store.vehicle;

import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcPhotoStore implements PhotoStore {
    private final JdbcClient db;

    JdbcPhotoStore(JdbcClient db) {
        this.db = db;
    }

    /** Reads one photo. */
    @Override
    public Optional<Photo> find(long id) {
        return db.sql("select content_type, data from vehicle_images where id = ?").param(id)
                .query((rs, n) -> new Photo(rs.getString(1), rs.getBytes(2))).optional();
    }

    /** Counts the photos of a vehicle. */
    @Override
    public int countFor(long vehicleId) {
        return db.sql("select count(*) from vehicle_images where vehicle_id = ?").param(vehicleId)
                .query(Integer.class).single();
    }

    /** Stores a photo of a vehicle. */
    @Override
    public void add(long vehicleId, Photo photo) {
        db.sql("insert into vehicle_images (vehicle_id, content_type, data) values (?, ?, ?)")
                .params(vehicleId, photo.contentType(), photo.data()).update();
    }

    /** Deletes a photo, but only from the vehicle that it belongs to. */
    @Override
    public void remove(long vehicleId, long photoId) {
        db.sql("delete from vehicle_images where id = ? and vehicle_id = ?").params(photoId, vehicleId).update();
    }
}
