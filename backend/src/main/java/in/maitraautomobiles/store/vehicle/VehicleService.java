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

    @Override
    public List<Vehicle> all() {
        return vehicles.findAll();
    }

    @Override
    public Vehicle get(long id) {
        return vehicles.find(id).orElseThrow(VehicleService::notFound);
    }

    @Override
    public List<Vehicle> inCartOf(long userId) {
        return vehicles.findInCart(userId);
    }

    @Transactional
    public Vehicle create(VehicleInput in) {
        return get(vehicles.insert(in));
    }

    @Transactional
    public Vehicle update(long id, VehicleInput in) {
        if (!vehicles.update(id, in)) {
            throw notFound();
        }
        return get(id);
    }

    @Transactional
    public void delete(long id) {
        if (!vehicles.hide(id)) {
            throw notFound();
        }
    }

    private static ApiException notFound() {
        return ApiException.notFound("This vehicle");
    }
}
