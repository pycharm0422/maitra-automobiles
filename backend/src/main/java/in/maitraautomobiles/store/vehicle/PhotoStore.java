package in.maitraautomobiles.store.vehicle;

import java.util.Optional;

/** Where photos are kept. Today that is the database. A file store can replace it by implementing this. */
interface PhotoStore {
    record Photo(String contentType, byte[] data) {}

    /** Gives one photo. Empty when it does not exist. */
    Optional<Photo> find(long id);

    /** Counts the photos of a vehicle. */
    int countFor(long vehicleId);

    /** Keeps a new photo of a vehicle. */
    void add(long vehicleId, Photo photo);

    /** Deletes a photo of a vehicle. */
    void remove(long vehicleId, long photoId);
}
