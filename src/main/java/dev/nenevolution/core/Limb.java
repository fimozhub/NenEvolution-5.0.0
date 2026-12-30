package dev.nenevolution.core;

/** Joint math for bending arms and legs. Model space: y points down, -z is forward. */
public final class Limb {
    private Limb() {}

    /** Elbow or knee and the reached end: {mx, my, mz, ex, ey, ez}. The joint bends towards the pole. */
    public static float[] solve(float[] root, float[] target, float upper, float lower, float[] pole) {
        double dx = target[0] - root[0], dy = target[1] - root[1], dz = target[2] - root[2];
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (distance < 1e-4) {
            dy = distance = 1;
        }
        double ux = dx / distance, uy = dy / distance, uz = dz / distance;
        double reach = Math.max(Math.abs(upper - lower) + 0.05, Math.min(upper + lower - 0.001, distance));
        double along = (upper * upper - lower * lower + reach * reach) / (2 * reach);
        double out = Math.sqrt(Math.max(0, upper * upper - along * along));
        double dot = pole[0] * ux + pole[1] * uy + pole[2] * uz;
        double px = pole[0] - dot * ux, py = pole[1] - dot * uy, pz = pole[2] - dot * uz;
        double length = Math.sqrt(px * px + py * py + pz * pz);
        if (length < 1e-4) {
            px = uz;
            py = 0;
            pz = -ux;
            length = Math.max(1e-4, Math.sqrt(px * px + pz * pz));
        }
        return new float[] {
                (float) (root[0] + ux * along + px / length * out),
                (float) (root[1] + uy * along + py / length * out),
                (float) (root[2] + uz * along + pz / length * out),
                (float) (root[0] + ux * reach), (float) (root[1] + uy * reach), (float) (root[2] + uz * reach)};
    }

    /** Rotations (x, y, z, applied in that order) that turn a part hanging down to point from a to b. */
    public static float[] aim(float ax, float ay, float az, float bx, float by, float bz) {
        double dx = bx - ax, dy = by - ay, dz = bz - az;
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length < 1e-5) return new float[] {0, 0, 0};
        dx /= length;
        dy /= length;
        dz /= length;
        // Shortest rotation from (0, 1, 0), so the skin does not twist.
        double w = 1 + dy, x = dz, z = -dx;
        double n = Math.sqrt(w * w + x * x + z * z);
        if (n < 1e-6) return new float[] {(float) Math.PI, 0, 0};
        w /= n;
        x /= n;
        z /= n;
        return new float[] {
                (float) Math.atan2(2 * w * x, 1 - 2 * x * x),
                (float) Math.asin(Math.max(-1, Math.min(1, -2 * x * z))),
                (float) Math.atan2(2 * w * z, 1 - 2 * z * z)};
    }
}
