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

    /** Gives the vehicles in a customer's cart. Calls VehicleCatalog.inCartOf. */
    public List<Vehicle> of(long userId) {
        return vehicles.inCartOf(userId);
    }

    /** Puts a vehicle in the cart, unless it is sold out. Calls VehicleCatalog.get and CartRepository.add. */
    void add(long userId, long vehicleId) {
        if (vehicles.get(vehicleId).stock() < 1) {
            throw ApiException.conflict("This vehicle is not available right now.");
        }
        cart.add(userId, vehicleId);
    }

    /** Takes these vehicles out of the cart. Calls CartRepository.remove. */
    public void remove(long userId, Collection<Long> vehicleIds) {
        vehicleIds.forEach(id -> cart.remove(userId, id));
    }
}
