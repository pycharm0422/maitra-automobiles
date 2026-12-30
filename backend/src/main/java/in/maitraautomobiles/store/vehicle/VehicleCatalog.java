package in.maitraautomobiles.store.vehicle;

import java.util.List;

/** What the rest of the store may ask about vehicles. Changing them is left to the admin's VehicleService. */
public interface VehicleCatalog {
    List<Vehicle> all();

    /** Throws "not found" when the vehicle does not exist or was deleted. */
    Vehicle get(long id);

    List<Vehicle> inCartOf(long userId);
}
