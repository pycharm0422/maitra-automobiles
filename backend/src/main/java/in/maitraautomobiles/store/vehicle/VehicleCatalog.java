package in.maitraautomobiles.store.vehicle;

import java.util.List;

/** What the rest of the store may ask about vehicles. Changing them is left to the admin's VehicleService. */
public interface VehicleCatalog {
    /** Gives everything on sale, with sold-out vehicles last. */
    List<Vehicle> all();

    /** Throws "not found" when the vehicle does not exist or was deleted. */
    Vehicle get(long id);

    /** Gives the vehicles in a customer's cart. */
    List<Vehicle> inCartOf(long userId);
}
