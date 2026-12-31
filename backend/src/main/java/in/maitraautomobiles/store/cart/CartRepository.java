package in.maitraautomobiles.store.cart;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class CartRepository {
    private final JdbcClient db;

    CartRepository(JdbcClient db) {
        this.db = db;
    }

    /** Stores a vehicle in a cart. Adding it twice changes nothing. */
    void add(long userId, long vehicleId) {
        db.sql("insert into cart_items (user_id, vehicle_id) values (?, ?) on conflict do nothing")
                .params(userId, vehicleId).update();
    }

    /** Deletes a vehicle from a cart. */
    void remove(long userId, long vehicleId) {
        db.sql("delete from cart_items where user_id = ? and vehicle_id = ?").params(userId, vehicleId).update();
    }
}
