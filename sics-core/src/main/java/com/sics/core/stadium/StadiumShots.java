package com.sics.core.stadium;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** All pictures of the ground: a ring of views round it, and for every block one of its seats and one from its seats. */
public final class StadiumShots {

    private static final List<StadiumShot> RING = new ArrayList<>();
    private static final Map<String, StadiumShot> BLOCKS = new HashMap<>();
    private static final Map<String, StadiumShot> SEATS = new HashMap<>();

    static {
        try (InputStream in = StadiumShots.class.getResourceAsStream("/stadium/shots.tsv")) {
            if (in == null) throw new IOException("stadium/shots.tsv is missing");
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] f = line.split("\t");
                StadiumShot shot = new StadiumShot(f[0], StadiumShot.Kind.valueOf(f[1]), f[2], f[3], f[4],
                        Double.parseDouble(f[5]), Double.parseDouble(f[6]), Double.parseDouble(f[7]),
                        Double.parseDouble(f[8]), Double.parseDouble(f[9]), Double.parseDouble(f[10]));
                switch (shot.getKind()) {
                    case RING: RING.add(shot); break;
                    case BLOCK: BLOCKS.put(shot.getBlockLabel(), shot); break;
                    default: SEATS.put(shot.getBlockLabel(), shot); break;
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private StadiumShots() {
    }

    /** Views round the ground in order, the first from the south. */
    public static List<StadiumShot> ring() {
        return Collections.unmodifiableList(RING);
    }

    /** Looking at the seats of a block. */
    public static StadiumShot ofBlock(String blockLabel) {
        return BLOCKS.get(blockLabel);
    }

    /** Looking at the pitch from the middle of a block. */
    public static StadiumShot fromBlock(String blockLabel) {
        return SEATS.get(blockLabel);
    }

    /** Position in the ring from which a place in the stands is seen from the front, across the field. */
    public static double ringPositionFacing(double x, double z) {
        double turn = Math.atan2(x, -z) / (2.0 * Math.PI);
        return (turn - Math.floor(turn)) * RING.size();
    }
}
