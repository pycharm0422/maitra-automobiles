package in.maitraautomobiles.store.vehicle;

import java.util.Optional;

/** Where photos are kept. Today that is the database. A file store can replace it by implementing this. */
interface PhotoStore {
    record Photo(String contentType, byte[] data) {}

    Optional<Photo> find(long id);

    int countFor(long vehicleId);

    void add(long vehicleId, Photo photo);

    void remove(long vehicleId, long photoId);
}
