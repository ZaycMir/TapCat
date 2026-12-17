package dev.strikefx;

/** One box of a vehicle / missile model. Position is the box centre, relative to the model origin (+Z = forward). */
public record Part(String block, float sx, float sy, float sz, float x, float y, float z, float yaw) {
    public Part(String block, float sx, float sy, float sz, float x, float y, float z) {
        this(block, sx, sy, sz, x, y, z, 0f);
    }
}
