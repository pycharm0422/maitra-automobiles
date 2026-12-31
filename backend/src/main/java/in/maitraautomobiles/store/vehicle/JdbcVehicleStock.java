package in.maitraautomobiles.store.vehicle;

import java.util.Collection;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional(propagation = Propagation.MANDATORY)
class JdbcVehicleStock implements VehicleStock {
    private final JdbcClient db;

    JdbcVehicleStock(JdbcClient db) {
        this.db = db;
    }

    /** Checks that every vehicle is in stock, then takes one of each. Calls lock and change. */
    @Override
    public boolean takeOneOfEach(Collection<Long> vehicleIds) {
        List<Integer> available = lock(vehicleIds);
        if (available.size() < vehicleIds.size() || available.stream().anyMatch(n -> n < 1)) {
            return false;
        }
        change(vehicleIds, -1);
        return true;
    }

    /** Puts one of each back in stock. Calls lock and change. */
    @Override
    public void giveBackOneOfEach(Collection<Long> vehicleIds) {
        lock(vehicleIds);
        change(vehicleIds, 1);
    }

    /**
     * Locks the vehicles and returns how many of each can be sold. Locking in id order keeps overlapping bookings from
     * blocking each other. "No key update" matters too: booking_items rows already share-lock their vehicles, and a
     * full update lock would deadlock against that.
     */
    private List<Integer> lock(Collection<Long> vehicleIds) {
        return db.sql("""
                select case when deleted_at is null then stock else 0 end from vehicles
                where id in (:ids) order by id for no key update""")
                .param("ids", vehicleIds).query(Integer.class).list();
    }

    /** Adds to the stock of these vehicles, or takes away when the number is negative. */
    private void change(Collection<Long> vehicleIds, int by) {
        db.sql("update vehicles set stock = stock + :by where id in (:ids)")
                .param("by", by).param("ids", vehicleIds).update();
    }
}
