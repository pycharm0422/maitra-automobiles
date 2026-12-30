package in.maitraautomobiles.store.cart;

import in.maitraautomobiles.store.common.ApiException;
import in.maitraautomobiles.store.vehicle.Vehicle;
import in.maitraautomobiles.store.vehicle.VehicleCatalog;
import java.util.Collection;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class CartService {
    private final CartRepository cart;
    private final VehicleCatalog vehicles;

    CartService(CartRepository cart, VehicleCatalog vehicles) {
        this.cart = cart;
        this.vehicles = vehicles;
    }

    public List<Vehicle> of(long userId) {
        return vehicles.inCartOf(userId);
    }

    void add(long userId, long vehicleId) {
        if (vehicles.get(vehicleId).stock() < 1) {
            throw ApiException.conflict("This vehicle is not available right now.");
        }
        cart.add(userId, vehicleId);
    }

    public void remove(long userId, Collection<Long> vehicleIds) {
        vehicleIds.forEach(id -> cart.remove(userId, id));
    }
}
