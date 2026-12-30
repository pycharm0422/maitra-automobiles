package in.maitraautomobiles.store.vehicle;

import in.maitraautomobiles.store.common.ApiException;
import org.springframework.stereotype.Service;

@Service
class PhotoService {
    private static final int MAX_PHOTOS = 8;

    private final PhotoStore photos;
    private final VehicleCatalog vehicles;

    PhotoService(PhotoStore photos, VehicleCatalog vehicles) {
        this.photos = photos;
        this.vehicles = vehicles;
    }

    PhotoStore.Photo get(long id) {
        return photos.find(id).orElseThrow(() -> ApiException.notFound("This photo"));
    }

    Vehicle add(long vehicleId, byte[] data) {
        vehicles.get(vehicleId);
        if (photos.countFor(vehicleId) >= MAX_PHOTOS) {
            throw ApiException.badRequest("A vehicle can have up to " + MAX_PHOTOS + " photos.");
        }
        photos.add(vehicleId, new PhotoStore.Photo(ImageType.of(data), data));
        return vehicles.get(vehicleId);
    }

    Vehicle remove(long vehicleId, long photoId) {
        photos.remove(vehicleId, photoId);
        return vehicles.get(vehicleId);
    }
}
