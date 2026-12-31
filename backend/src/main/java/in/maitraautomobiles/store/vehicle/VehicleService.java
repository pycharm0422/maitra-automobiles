package in.maitraautomobiles.store.vehicle;

import in.maitraautomobiles.store.common.ApiException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class VehicleService implements VehicleCatalog {
    private final VehicleRepository vehicles;

    VehicleService(VehicleRepository vehicles) {
        this.vehicles = vehicles;
    }

    /** Gives every vehicle on sale. Calls VehicleRepository.findAll. */
    @Override
    public List<Vehicle> all() {
        return vehicles.findAll();
    }

    /** Gives one vehicle, or throws "not found". Calls VehicleRepository.find. */
    @Override
    public Vehicle get(long id) {
        return vehicles.find(id).orElseThrow(VehicleService::notFound);
    }

    /** Gives the vehicles in a customer's cart. Calls VehicleRepository.findInCart. */
    @Override
    public List<Vehicle> inCartOf(long userId) {
        return vehicles.findInCart(userId);
    }

    /** Adds a vehicle and gives it back with its new id. Calls VehicleRepository.insert and get. */
    @Transactional
    public Vehicle create(VehicleInput in) {
        return get(vehicles.insert(in));
    }

    /** Changes a vehicle and gives it back. Calls VehicleRepository.update and get. */
    @Transactional
    public Vehicle update(long id, VehicleInput in) {
        if (!vehicles.update(id, in)) {
            throw notFound();
        }
        return get(id);
    }

    /** Takes a vehicle off the website. Past bookings keep it. Calls VehicleRepository.hide. */
    @Transactional
    public void delete(long id) {
        if (!vehicles.hide(id)) {
            throw notFound();
        }
    }

    /** Makes the error for a vehicle that does not exist. */
    private static ApiException notFound() {
        return ApiException.notFound("This vehicle");
    }
}
