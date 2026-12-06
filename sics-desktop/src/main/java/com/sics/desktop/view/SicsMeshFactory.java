package com.sics.desktop.view;

import com.sics.core.model.Seat;
import com.sics.core.model.SeatStatus;
import com.sics.core.model.StandCategory;
import com.sics.core.stadium.StandGeometrySpec;
import com.sics.core.stadium.SylhetStadiumBlueprint;
import com.sics.desktop.model.LightingMode;
import javafx.scene.Group;
import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Box;
import javafx.scene.shape.CullFace;
import javafx.scene.shape.Cylinder;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.Sphere;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.shape.VertexFormat;
import javafx.scene.transform.Rotate;

import java.awt.AlphaComposite;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Architectural & Cinematic-Anime SICS 3D geometry/texture factory:
 * - Analytical smooth vertex normals (VertexFormat.POINT_NORMAL_TEXCOORD) for silky Gouraud/Phong shading
 * - Zero sharp stacked boxes; curved architectural pavilions, catenary tensile sails, sculpted chairs
 * - Solo Leveling / twilight stadium atmosphere with radial mist-blended terrain and floodlight beams
 * - Material-batched seat meshes (<= 6 draw calls) for smooth CPU/GPU performance on lightweight machines
 */
public final class SicsMeshFactory {

    public enum SeatMaterialBucket {
        VIP_TAN,
        CHAMPAGNE,
        SAGE,
        CRIMSON,
        LAWN_MAT,
        BOOKED
    }

    private SicsMeshFactory() {
    }

    public static SeatMaterialBucket bucketForSeat(Seat s) {
        if (s.getStatus() == SeatStatus.BOOKED) {
            return SeatMaterialBucket.BOOKED;
        }
        if (StandCategory.GREEN_GALLERY.name().equals(s.getStandCode())) {
            return SeatMaterialBucket.LAWN_MAT;
        }
        if (s.getStandCode().startsWith("GRAND_STAND")) {
            return SeatMaterialBucket.VIP_TAN;
        }
        if (StandCategory.CLUB_HOUSE_UPPER.name().equals(s.getStandCode())) {
            return SeatMaterialBucket.CHAMPAGNE;
        }
        return (s.getSeatNumber() % 7 == 0 || s.getSeatNumber() % 7 == 1)
                ? SeatMaterialBucket.CRIMSON
                : SeatMaterialBucket.SAGE;
    }

    public static Map<SeatMaterialBucket, MeshView> buildBatchedSeatMeshes(
            List<Seat> seats, Map<SeatMaterialBucket, PhongMaterial> materials) {
        return buildBatchedSeatMeshes(seats, materials, Collections.emptySet());
    }

    /**
     * Merges non-highlighted stadium seats into <= 6 smooth-shaded material-batched MeshViews.
     * Excluding active-row/selected IDs avoids Z-fighting when highlighting selected rows.
     */
    public static Map<SeatMaterialBucket, MeshView> buildBatchedSeatMeshes(
            List<Seat> seats, Map<SeatMaterialBucket, PhongMaterial> materials, Set<Long> excludedSeatIds) {
        TriangleMesh chairTemplate = createSculptedSeatMesh();
        TriangleMesh matTemplate = createGreenGalleryMatMesh();

        float[] chairPts = new float[chairTemplate.getPoints().size()];
        chairTemplate.getPoints().toArray(chairPts);
        float[] chairNorms = new float[chairTemplate.getNormals().size()];
        chairTemplate.getNormals().toArray(chairNorms);
        int[] chairFaces = new int[chairTemplate.getFaces().size()];
        chairTemplate.getFaces().toArray(chairFaces);

        float[] matPts = new float[matTemplate.getPoints().size()];
        matTemplate.getPoints().toArray(matPts);
        float[] matNorms = new float[matTemplate.getNormals().size()];
        matTemplate.getNormals().toArray(matNorms);
        int[] matFaces = new int[matTemplate.getFaces().size()];
        matTemplate.getFaces().toArray(matFaces);

        Map<SeatMaterialBucket, List<Float>> bucketPts = new EnumMap<>(SeatMaterialBucket.class);
        Map<SeatMaterialBucket, List<Float>> bucketNorms = new EnumMap<>(SeatMaterialBucket.class);
        Map<SeatMaterialBucket, List<Integer>> bucketFaces = new EnumMap<>(SeatMaterialBucket.class);
        for (SeatMaterialBucket b : SeatMaterialBucket.values()) {
            bucketPts.put(b, new ArrayList<>());
            bucketNorms.put(b, new ArrayList<>());
            bucketFaces.put(b, new ArrayList<>());
        }

        for (Seat s : seats) {
            if (excludedSeatIds.contains(s.getId())) continue;
            SeatMaterialBucket bucket = bucketForSeat(s);
            boolean isGreen = StandCategory.GREEN_GALLERY.name().equals(s.getStandCode());
            float[] srcPts = isGreen ? matPts : chairPts;
            float[] srcNorms = isGreen ? matNorms : chairNorms;
            int[] srcFaces = isGreen ? matFaces : chairFaces;

            List<Float> dstPts = bucketPts.get(bucket);
            List<Float> dstNorms = bucketNorms.get(bucket);
            List<Integer> dstFaces = bucketFaces.get(bucket);
            int vertexOffset = dstPts.size() / 3;

            double rad = Math.atan2(-s.getPosX(), -s.getPosZ());
            float cos = (float) Math.cos(rad);
            float sin = (float) Math.sin(rad);
            float sx = (float) s.getPosX();
            float sy = (float) s.getPosY();
            float sz = (float) s.getPosZ();

            for (int i = 0; i < srcPts.length; i += 3) {
                float lx = srcPts[i], ly = srcPts[i + 1], lz = srcPts[i + 2];
                dstPts.add(sx + lx * cos + lz * sin);
                dstPts.add(sy + ly);
                dstPts.add(sz - lx * sin + lz * cos);

                float nx = srcNorms[i], ny = srcNorms[i + 1], nz = srcNorms[i + 2];
                dstNorms.add(nx * cos + nz * sin);
                dstNorms.add(ny);
                dstNorms.add(-nx * sin + nz * cos);
            }
            // POINT_NORMAL_TEXCOORD face format has 3 ints per vertex: pIdx, nIdx, tIdx
            for (int i = 0; i < srcFaces.length; i += 3) {
                dstFaces.add(srcFaces[i] + vertexOffset);
                dstFaces.add(srcFaces[i + 1] + vertexOffset);
                dstFaces.add(0);
            }
        }

        Map<SeatMaterialBucket, MeshView> result = new EnumMap<>(SeatMaterialBucket.class);
        for (SeatMaterialBucket b : SeatMaterialBucket.values()) {
            List<Float> pts = bucketPts.get(b);
            if (pts.isEmpty()) continue;
            TriangleMesh mesh = new TriangleMesh(VertexFormat.POINT_NORMAL_TEXCOORD);
            mesh.getTexCoords().addAll(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f);
            float[] pArr = new float[pts.size()];
            for (int i = 0; i < pts.size(); i++) pArr[i] = pts.get(i);
            List<Float> nList = bucketNorms.get(b);
            float[] nArr = new float[nList.size()];
            for (int i = 0; i < nList.size(); i++) nArr[i] = nList.get(i);
            List<Integer> fList = bucketFaces.get(b);
            int[] fArr = new int[fList.size()];
            for (int i = 0; i < fList.size(); i++) fArr[i] = fList.get(i);
            mesh.getPoints().addAll(pArr);
            mesh.getNormals().addAll(nArr);
            mesh.getFaces().addAll(fArr);

            MeshView view = new MeshView(mesh);
            view.setCullFace(CullFace.NONE);
            view.setMaterial(materials.get(b));
            result.put(b, view);
        }
        return result;
    }

    public static Seat findNearestSeat(List<Seat> seats, double wx, double wy, double wz, double maxRadius) {
        double maxSq = maxRadius * maxRadius;
        Seat best = null;
        double bestDistSq = maxSq;
        for (Seat s : seats) {
            double dx = s.getPosX() - wx;
            double dy = s.getPosY() - wy;
            double dz = s.getPosZ() - wz;
            double dSq = dx * dx + dy * dy + dz * dz;
            if (dSq < bestDistSq) {
                bestDistSq = dSq;
                best = s;
            }
        }
        return best;
    }

    /** Creates an atmospheric twilight/day sky dome around the stadium valley (1 draw call). */
    public static MeshView buildAtmosphericSkyDome(LightingMode mode) {
        TriangleMesh sphere = new TriangleMesh();
        int uSteps = 32;
        int vSteps = 18;
        float radius = 380f;

        for (int iv = 0; iv <= vSteps; iv++) {
            float v = (float) iv / vSteps;
            double phi = Math.PI * v;
            float y = (float) (radius * Math.cos(phi));
            float ringR = (float) (radius * Math.sin(phi));
            for (int iu = 0; iu <= uSteps; iu++) {
                float u = (float) iu / uSteps;
                double theta = 2.0 * Math.PI * u;
                sphere.getPoints().addAll((float) (ringR * Math.cos(theta)), y, (float) (ringR * Math.sin(theta)));
                sphere.getTexCoords().addAll(u, v);
            }
        }
        int stride = uSteps + 1;
        for (int iv = 0; iv < vSteps; iv++) {
            for (int iu = 0; iu < uSteps; iu++) {
                int p0 = iv * stride + iu;
                int p1 = p0 + 1;
                int p2 = p0 + stride;
                int p3 = p2 + 1;
                sphere.getFaces().addAll(p0, p0, p1, p1, p2, p2);
                sphere.getFaces().addAll(p1, p1, p3, p3, p2, p2);
            }
        }

        Image skyImg = createSkyDomeTexture(1024, 512, mode);
        PhongMaterial skyMat = new PhongMaterial();
        skyMat.setDiffuseMap(skyImg);
        skyMat.setSelfIlluminationMap(skyImg);

        MeshView dome = new MeshView(sphere);
        dome.setMaterial(skyMat);
        dome.setCullFace(CullFace.NONE);
        dome.setMouseTransparent(true);
        return dome;
    }

    public static Image createSkyDomeTexture(int width, int height, LightingMode mode) {
        BufferedImage buf = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = buf.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int horizonY = (int) (height * 0.50);
        if (mode == LightingMode.FLOODLIT_NIGHT) {
            // Solo Leveling / Black Clover twilight aesthetic: abyssal indigo zenith -> slate twilight -> amber/crimson mist rim
            g.setPaint(new GradientPaint(0, 0, new java.awt.Color(4, 7, 18),
                    0, height * 0.34f, new java.awt.Color(15, 22, 46)));
            g.fillRect(0, 0, width, (int) (height * 0.35f));

            g.setPaint(new GradientPaint(0, height * 0.34f, new java.awt.Color(15, 22, 46),
                    0, horizonY - 10, new java.awt.Color(34, 42, 78)));
            g.fillRect(0, (int) (height * 0.34f), width, horizonY - (int) (height * 0.34f));

            g.setPaint(new GradientPaint(0, horizonY - 22, new java.awt.Color(48, 52, 88),
                    0, horizonY + 8, new java.awt.Color(126, 78, 68)));
            g.fillRect(0, horizonY - 22, width, 32);

            g.setColor(new java.awt.Color(6, 9, 20));
            g.fillRect(0, horizonY + 8, width, height - (horizonY + 8));

            // Fine twilight stars & soft horizon cirrus streaks (zero solid ovals!)
            for (int i = 0; i < 160; i++) {
                int sx = Math.abs(((i * 197 + 43) * 7919) % width);
                int sy = 10 + Math.abs(((i * 89 + 17) * 3571) % Math.max(1, (int) (height * 0.34)));
                int alpha = 90 + (i % 5) * 35;
                g.setColor(new java.awt.Color(214, 228, 255, alpha));
                g.fillRect(sx, sy, (i % 9 == 0) ? 2 : 1, (i % 9 == 0) ? 2 : 1);
            }
            for (int i = 0; i < 24; i++) {
                int sx = (i * 53) % width;
                int sy = horizonY - 12 - (i % 4) * 9;
                int sw = 120 + (i % 4) * 60;
                g.setPaint(new GradientPaint(sx, sy, new java.awt.Color(218, 148, 92, 0),
                        sx + sw * 0.5f, sy, new java.awt.Color(218, 148, 92, 34), true));
                g.fillRoundRect(sx, sy, sw, 4, 4, 4);
            }
        } else {
            // Luminous anime match-day azure sky (vibrant cerulean rising from horizon mist)
            g.setPaint(new GradientPaint(0, 0, new java.awt.Color(24, 78, 172),
                    0, horizonY - 12, new java.awt.Color(86, 162, 232)));
            g.fillRect(0, 0, width, horizonY);

            g.setPaint(new GradientPaint(0, horizonY - 14, new java.awt.Color(112, 182, 240),
                    0, horizonY + 14, new java.awt.Color(168, 214, 242)));
            g.fillRect(0, horizonY - 14, width, height - (horizonY - 14));

            for (int i = 0; i < 24; i++) {
                int sx = (i * 59) % width;
                int sy = horizonY - 26 - (i % 5) * 14;
                int sw = 135 + (i % 3) * 55;
                g.setColor(new java.awt.Color(255, 255, 255, 58));
                g.fillRoundRect(sx, sy, sw, 10, 10, 10);
            }
        }
        g.dispose();

        WritableImage out = new WritableImage(width, height);
        int[] argb = buf.getRGB(0, 0, width, height, null, 0, width);
        out.getPixelWriter().setPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), argb, 0, width);
        return out;
    }

    public static Image createStripedOutfieldTexture(int width, int height) {
        WritableImage img = new WritableImage(width, height);
        PixelWriter pw = img.getPixelWriter();
        double cx = width * 0.5;
        double cy = height * 0.5;

        for (int y = 0; y < height; y++) {
            int stripe = (y / 22) % 2;
            Color turf = stripe == 0 ? ThemeTokens.TURF_DARK : ThemeTokens.TURF_LIGHT;
            for (int x = 0; x < width; x++) {
                double nx = (x - cx) / (width * 0.475);
                double ny = (y - cy) / (height * 0.475);
                double r2 = nx * nx + ny * ny;

                double ix = (x - cx) / (width * 0.21);
                double iy = (y - cy) / (height * 0.195);
                double ir2 = ix * ix + iy * iy;

                int hash = ((x * 73856093) ^ (y * 19349663)) & 0xFF;
                double grain = 0.96 + (hash / 255.0) * 0.08;

                if (r2 > 0.988 && r2 < 1.005) {
                    pw.setColor(x, y, Color.rgb(218, 226, 214));
                } else if (ir2 > 0.966 && ir2 < 1.022) {
                    pw.setColor(x, y, Color.rgb(184, 198, 180));
                } else if (r2 <= 1.0) {
                    double radialShade = (1.0 - 0.14 * Math.min(1.0, r2)) * grain;
                    pw.setColor(x, y, turf.deriveColor(0, 1.0, radialShade, 1.0));
                } else {
                    pw.setColor(x, y, Color.rgb(32, 37, 42).deriveColor(0, 1.0, grain, 1.0));
                }
            }
        }
        return img;
    }

    public static Image createConcreteGrainTexture(int size, Color baseColor) {
        WritableImage img = new WritableImage(size, size);
        PixelWriter pw = img.getPixelWriter();
        for (int y = 0; y < size; y++) {
            boolean seam = (y % 32 == 0);
            for (int x = 0; x < size; x++) {
                boolean vSeam = (x % 64 == 0);
                int hash = ((x * 83492791) ^ (y * 297121507)) & 0xFF;
                double mod = (seam || vSeam) ? 0.91 : (0.96 + (hash / 255.0) * 0.07);
                pw.setColor(x, y, baseColor.deriveColor(0, 1.0, mod, 1.0));
            }
        }
        return img;
    }

    /**
     * ContextBD SICS Master-Plan Site Map (1024x1024 across 770m x 770m valley = 1 draw call):
     * - Circular Perimeter Boulevard, Lakatura Main Approach Road & Airport Spur
     * - Main Gate-01 North VIP Arrival Plaza, Eastern Spectator Entry Plaza & Parking Courts
     * - NE Lakatura Retention Lake, SW Outer Practice Ground (Ground 2), and Tea-Estate Contours fading into twilight fog
     */
    public static Image createTerrainHorizonTexture(int size) {
        BufferedImage buf = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = buf.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        // 1) Base Lakatura tea-garden grass gradient
        g.setColor(new java.awt.Color(24, 52, 33));
        g.fillRect(0, 0, size, size);

        // Subtle West/NW tea-estate hillside contour bands
        g.setStroke(new java.awt.BasicStroke(Math.max(4f, size * 0.012f)));
        for (int ring = 0; ring < 9; ring++) {
            float radius = size * (0.20f + ring * 0.036f);
            g.setColor(ring % 2 == 0 ? new java.awt.Color(30, 64, 40, 140) : new java.awt.Color(20, 44, 28, 130));
            g.drawOval((int) (size * 0.34 - radius), (int) (size * 0.36 - radius), (int) (radius * 2), (int) (radius * 2));
        }

        // Helper scale: 770m (-385..+385) mapped to [0..size]
        final double sc = size / 770.0;
        final double ox = size * 0.5;
        final double oy = size * 0.5;

        // 2) NE Retention Lake / Water Body beside the East approach
        double lakeX = ox + 162 * sc, lakeY = oy - 78 * sc;
        g.setColor(new java.awt.Color(42, 54, 48));
        g.fillOval((int) (lakeX - 42 * sc), (int) (lakeY - 26 * sc), (int) (84 * sc), (int) (52 * sc));
        g.setColor(new java.awt.Color(20, 52, 80));
        g.fillOval((int) (lakeX - 38 * sc), (int) (lakeY - 23 * sc), (int) (76 * sc), (int) (46 * sc));
        g.setColor(new java.awt.Color(38, 78, 110, 90));
        g.fillOval((int) (lakeX - 24 * sc), (int) (lakeY - 14 * sc), (int) (48 * sc), (int) (26 * sc));

        // 3) SW Outer Practice Ground (Ground 2 - 8.73 acres) + 3 clay practice strips
        double pgX = ox - 92 * sc, pgY = oy + 178 * sc;
        g.setColor(new java.awt.Color(32, 82, 42));
        g.fillOval((int) (pgX - 46 * sc), (int) (pgY - 34 * sc), (int) (92 * sc), (int) (68 * sc));
        g.setStroke(new java.awt.BasicStroke((float) (1.2 * sc)));
        g.setColor(new java.awt.Color(196, 210, 198, 180));
        g.drawOval((int) (pgX - 44 * sc), (int) (pgY - 32 * sc), (int) (88 * sc), (int) (64 * sc));
        g.setColor(new java.awt.Color(148, 134, 102));
        g.fillRect((int) (pgX - 4 * sc), (int) (pgY - 9 * sc), (int) (8 * sc), (int) (18 * sc));

        // 4) Main Gate-01 North Arrival Courtyard Plaza & East Concourse Forecourt
        g.setColor(new java.awt.Color(48, 55, 68));
        g.fillRoundRect((int) (ox - 48 * sc), (int) (oy - 122 * sc), (int) (96 * sc), (int) (28 * sc), (int) (10 * sc), (int) (10 * sc));
        g.fillOval((int) (ox + 84 * sc), (int) (oy - 48 * sc), (int) (34 * sc), (int) (96 * sc));

        // VIP & Public Parking Courts (North-West & South-East)
        g.fillRoundRect((int) (ox - 92 * sc), (int) (oy - 134 * sc), (int) (38 * sc), (int) (24 * sc), (int) (6 * sc), (int) (6 * sc));
        g.fillRoundRect((int) (ox + 56 * sc), (int) (oy + 114 * sc), (int) (54 * sc), (int) (34 * sc), (int) (6 * sc), (int) (6 * sc));

        // Painted white parking bays
        g.setStroke(new java.awt.BasicStroke((float) Math.max(1.0, 0.7 * sc)));
        g.setColor(new java.awt.Color(200, 208, 220, 165));
        for (int p = 0; p < 8; p++) {
            int pxN = (int) (ox + (-88 + p * 4.5) * sc);
            g.drawLine(pxN, (int) (oy - 132 * sc), pxN, (int) (oy - 124 * sc));
            int pxS = (int) (ox + (60 + p * 6.2) * sc);
            g.drawLine(pxS, (int) (oy + 117 * sc), pxS, (int) (oy + 127 * sc));
        }

        // 5) Stadium Loop Perimeter Road + North Lakatura Road + East Airport Avenue + South Link
        g.setColor(new java.awt.Color(56, 63, 76));
        g.setStroke(new java.awt.BasicStroke((float) (13.0 * sc), java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
        drawSiteRoads(g, ox, oy, sc);

        g.setColor(new java.awt.Color(24, 28, 36));
        g.setStroke(new java.awt.BasicStroke((float) (10.2 * sc), java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
        drawSiteRoads(g, ox, oy, sc);

        // Crisp dashed lane centerline
        float dashLen = (float) Math.max(4f, 6.0 * sc);
        g.setColor(new java.awt.Color(216, 204, 152, 165));
        g.setStroke(new java.awt.BasicStroke((float) Math.max(1f, 0.75 * sc),
                java.awt.BasicStroke.CAP_BUTT, java.awt.BasicStroke.JOIN_ROUND, 10f, new float[]{dashLen, dashLen}, 0f));
        drawSiteRoads(g, ox, oy, sc);

        // 6) Smooth radial twilight mist blending outer edges cleanly into sky dome horizon
        RadialGradientPaint horizonMist = new RadialGradientPaint(
                new Point2D.Float(size * 0.5f, size * 0.5f),
                size * 0.50f,
                new float[]{0.0f, 0.48f, 0.80f, 1.0f},
                new java.awt.Color[]{
                        new java.awt.Color(10, 14, 28, 0),
                        new java.awt.Color(10, 14, 28, 0),
                        new java.awt.Color(10, 14, 28, 175),
                        new java.awt.Color(8, 11, 22, 255)
                });
        g.setPaint(horizonMist);
        g.fillRect(0, 0, size, size);
        g.dispose();

        WritableImage out = new WritableImage(size, size);
        int[] argb = buf.getRGB(0, 0, size, size, null, 0, size);
        out.getPixelWriter().setPixels(0, 0, size, size, PixelFormat.getIntArgbInstance(), argb, 0, size);
        return out;
    }

    private static void drawSiteRoads(Graphics2D g, double ox, double oy, double sc) {
        // Circular stadium loop avenue
        g.drawOval((int) (ox - 112 * sc), (int) (oy - 118 * sc), (int) (224 * sc), (int) (236 * sc));
        // North Main Gate-01 approach highway
        g.drawLine((int) ox, (int) (oy - 118 * sc), (int) (ox - 24 * sc), 0);
        // Eastern approach road curving toward Sylhet Airport Road (+X, +Z)
        g.drawLine((int) (ox + 112 * sc), (int) (oy - 8 * sc), (int) (ox + 380 * sc), (int) (oy + 110 * sc));
        // South service road linking Media Center & Outer Practice Ground (Ground 2)
        g.drawLine((int) ox, (int) (oy + 118 * sc), (int) (ox - 40 * sc), (int) (oy + 380 * sc));
        g.drawLine((int) (ox - 92 * sc), (int) (oy + 74 * sc), (int) (ox - 148 * sc), (int) (oy + 148 * sc));
    }

    /** Architectural VIP lounge window facade with warm interior cove illumination. */
    public static Image createPavilionGlassTexture(int width, int height) {
        BufferedImage buf = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = buf.createGraphics();
        g.setPaint(new GradientPaint(0, 0, new java.awt.Color(18, 28, 44),
                0, height, new java.awt.Color(36, 54, 78)));
        g.fillRect(0, 0, width, height);

        // Warm golden hospitality ceiling glow inside the glass panes
        g.setPaint(new GradientPaint(0, height * 0.15f, new java.awt.Color(246, 198, 108, 120),
                0, height * 0.55f, new java.awt.Color(34, 48, 72, 10)));
        g.fillRect(0, (int) (height * 0.12f), width, (int) (height * 0.45f));

        // Subtle aluminum mullions & spandrel transom lines
        g.setColor(new java.awt.Color(18, 22, 32));
        g.fillRect(0, height / 2 - 2, width, 4);
        for (int x = 0; x < width; x += width / 8) {
            g.fillRect(x, 0, 3, height);
        }
        g.dispose();

        WritableImage out = new WritableImage(width, height);
        int[] argb = buf.getRGB(0, 0, width, height, null, 0, width);
        out.getPixelWriter().setPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), argb, 0, width);
        return out;
    }

    public static Image createFloodlightHaloTexture(int size) {
        BufferedImage buf = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = buf.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        RadialGradientPaint rgp = new RadialGradientPaint(
                new Point2D.Float(size * 0.5f, size * 0.5f),
                size * 0.5f,
                new float[]{0.0f, 0.25f, 0.62f, 1.0f},
                new java.awt.Color[]{
                        new java.awt.Color(255, 250, 232, 230),
                        new java.awt.Color(255, 222, 148, 110),
                        new java.awt.Color(224, 178, 96, 28),
                        new java.awt.Color(224, 178, 96, 0)
                });
        g.setPaint(rgp);
        g.setComposite(AlphaComposite.Src);
        g.fillRect(0, 0, size, size);
        g.dispose();

        WritableImage out = new WritableImage(size, size);
        int[] argb = buf.getRGB(0, 0, size, size, null, 0, widthOrSize(size));
        out.getPixelWriter().setPixels(0, 0, size, size, PixelFormat.getIntArgbInstance(), argb, 0, size);
        return out;
    }

    private static int widthOrSize(int s) { return s; }

    public static Image createLedBannerTexture(int width, int height, String message) {
        BufferedImage buf = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = buf.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        g.setColor(new java.awt.Color(8, 10, 16));
        g.fillRect(0, 0, width, height);
        g.setColor(new java.awt.Color(52, 60, 76));
        g.fillRect(0, 0, width, 3);
        g.fillRect(0, height - 3, width, 3);

        int fontSize = Math.max(14, (int) (height * 0.34));
        g.setFont(new Font("SansSerif", Font.BOLD, fontSize));
        int baseline = (height + fontSize) / 2 - Math.max(3, fontSize / 6);

        String text = message + "     ·     " + message + "     ·     ";
        int x = 24;
        for (int i = 0; i < text.length() && x < width - 20; i++) {
            char ch = text.charAt(i);
            if (ch == '৳' || Character.isDigit(ch)) {
                g.setColor(new java.awt.Color(245, 196, 81));
            } else if (ch == '·') {
                g.setColor(new java.awt.Color(125, 140, 164));
            } else {
                g.setColor(new java.awt.Color(232, 236, 244));
            }
            g.drawString(String.valueOf(ch), x, baseline);
            x += g.getFontMetrics().charWidth(ch);
        }
        g.dispose();

        WritableImage out = new WritableImage(width, height);
        int[] argb = buf.getRGB(0, 0, width, height, null, 0, width);
        out.getPixelWriter().setPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), argb, 0, width);
        return out;
    }

    public static Image createGiantScreenTexture(int width, int height, String matchTitle) {
        BufferedImage buf = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = buf.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        GradientPaint gp = new GradientPaint(
                0, 0, new java.awt.Color(8, 12, 22),
                width, height, new java.awt.Color(18, 26, 42));
        g.setPaint(gp);
        g.fillRect(0, 0, width, height);

        g.setColor(new java.awt.Color(234, 179, 8));
        g.drawRoundRect(6, 6, width - 12, height - 12, 16, 16);

        g.setColor(new java.awt.Color(245, 196, 81));
        g.setFont(new Font("SansSerif", Font.BOLD, height / 6));
        g.drawString("SYLHET INT'L CRICKET STADIUM", 24, height / 3);

        g.setColor(new java.awt.Color(244, 246, 250));
        g.setFont(new Font("SansSerif", Font.BOLD, height / 7));
        g.drawString(matchTitle, 24, (int) (height * 0.60));

        g.setColor(new java.awt.Color(156, 163, 175));
        g.setFont(new Font("SansSerif", Font.PLAIN, height / 8));
        g.drawString("3D Seat Sightline & Ticketing  ·  BDT ৳ 200 – 2,000", 24, (int) (height * 0.84));
        g.dispose();

        WritableImage out = new WritableImage(width, height);
        int[] argb = buf.getRGB(0, 0, width, height, null, 0, width);
        out.getPixelWriter().setPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), argb, 0, width);
        return out;
    }

    /** Smooth-shaded, low-poly CPU/GPU-friendly bucket chair (~150 tris, still rounded via VertexFormat normals). */
    public static TriangleMesh createSculptedSeatMesh() {
        MeshDataBuilder b = new MeshDataBuilder(false);
        b.addLoftedTubeRing(0f, -0.42f, -0.02f, 0.13f, 0f, -0.34f, -0.02f, 0.08f, 6);
        b.addLoftedTubeRing(0f, -0.34f, -0.02f, 0.08f, 0f, -0.06f, 0.00f, 0.09f, 6);

        float[] zSlices = {-0.20f, -0.02f, 0.16f, 0.27f};
        float[] xRadii = {0.20f, 0.25f, 0.24f, 0.17f};
        float[] yTops = {0.04f, 0.03f, 0.03f, -0.03f};
        float[] yBots = {-0.05f, -0.06f, -0.06f, -0.09f};
        b.addRoundedLoftSlab(zSlices, xRadii, yTops, yBots, 4);

        int xSegs = 4;
        int ySegs = 3;
        float[] rowY = {0.02f, 0.28f, 0.54f};
        float[] rowW = {0.24f, 0.25f, 0.20f};
        float[] rowZ = {-0.17f, -0.21f, -0.25f};
        float[] cupCurve = {0.06f, 0.07f, 0.05f};
        b.addCurvedShell(xSegs, ySegs, rowY, rowW, rowZ, cupCurve, 0.052f);

        for (float side : new float[]{-1f, 1f}) {
            b.addLoftedTubeRing(side * 0.25f, 0.22f, -0.14f, 0.026f, side * 0.25f, 0.17f, 0.15f, 0.024f, 5);
        }
        return b.buildSmooth();
    }

    /** Smooth-shaded rounded lawn cushion pad sitting visibly atop Green Gallery grass terraces. */
    public static TriangleMesh createGreenGalleryMatMesh() {
        MeshDataBuilder b = new MeshDataBuilder(true);
        float[] zSlices = {-0.34f, -0.18f, 0.0f, 0.18f, 0.34f};
        float[] xRadii = {0.32f, 0.44f, 0.48f, 0.44f, 0.32f};
        float[] yTops = {-0.18f, -0.15f, -0.14f, -0.15f, -0.18f};
        float[] yBots = {-0.41f, -0.41f, -0.41f, -0.41f, -0.41f};
        b.addRoundedLoftSlab(zSlices, xRadii, yTops, yBots, 8);
        return b.buildSmooth();
    }

    public static Group buildStaticArchitectureGroup(List<MeshView> scrollingLedRibbons) {
        Group root = new Group();
        root.getChildren().addAll(
                buildLandscapeAndPitch(),
                buildExteriorMasterPlanStructures(),
                buildOuterStadiumConcourseShell(),
                buildAllSteppedRiserStands(),
                buildGrandStandNorth(),
                buildMediaCenterSouth(),
                buildEasternGalleryStructureAndTensileCanopies(),
                createGreenGalleryHillockMesh(),
                buildGreenGalleryAccents(),
                buildLakaturaFoliageClusters(),
                buildWesternGalleryAndGiantScreen(),
                buildScrollingLedRibbons(scrollingLedRibbons)
        );
        return root;
    }

    public static Group buildStaticArchitectureGroup() {
        return buildStaticArchitectureGroup(new ArrayList<>());
    }

    private static Group buildLandscapeAndPitch() {
        Group g = new Group();

        MeshView terrain = new MeshView(createContinuousLakaturaTerrainMesh());
        PhongMaterial terrainMat = new PhongMaterial();
        terrainMat.setDiffuseMap(createTerrainHorizonTexture(1024));
        terrain.setMaterial(terrainMat);
        terrain.setCullFace(CullFace.NONE);
        g.getChildren().add(terrain);

        Cylinder outfield = new Cylinder(1.0, 0.14, 84);
        outfield.setScaleX(SylhetStadiumBlueprint.FIELD_RADIUS_X + 4.5);
        outfield.setScaleZ(SylhetStadiumBlueprint.FIELD_RADIUS_Z + 4.5);
        outfield.setTranslateY(0.02);
        PhongMaterial turfMat = new PhongMaterial();
        turfMat.setDiffuseMap(createStripedOutfieldTexture(1024, 1024));
        outfield.setMaterial(turfMat);
        g.getChildren().add(outfield);

        Box square = new Box(16.5, 0.05, 22.8);
        square.setTranslateY(0.10);
        square.setMaterial(new PhongMaterial(ThemeTokens.PITCH_SQUARE));
        g.getChildren().add(square);

        PhongMaterial stripMat = new PhongMaterial(ThemeTokens.PITCH_CLAY);
        for (int i = -2; i <= 2; i++) {
            Box strip = new Box(2.65, 0.06, SylhetStadiumBlueprint.PITCH_LENGTH);
            strip.setTranslateX(i * 3.15);
            strip.setTranslateY(0.12);
            strip.setMaterial(stripMat);
            g.getChildren().add(strip);
        }

        PhongMaterial whiteMat = new PhongMaterial(Color.rgb(218, 222, 216));
        PhongMaterial stumpMat = new PhongMaterial(Color.rgb(206, 178, 118));
        for (int endSign : new int[]{-1, 1}) {
            Box crease = new Box(3.66, 0.07, 0.12);
            crease.setTranslateY(0.13);
            crease.setTranslateZ(endSign * 8.8);
            crease.setMaterial(whiteMat);
            g.getChildren().add(crease);

            for (int s = -1; s <= 1; s++) {
                Cylinder stump = new Cylinder(0.045, 0.74, 8);
                stump.setTranslateX(s * 0.11);
                stump.setTranslateY(0.49);
                stump.setTranslateZ(endSign * 10.06);
                stump.setMaterial(stumpMat);
                g.getChildren().add(stump);
            }
        }
        return g;
    }

    private static TriangleMesh createContinuousLakaturaTerrainMesh() {
        int grid = 40;
        float span = 385f;
        MeshDataBuilder b = new MeshDataBuilder(true);
        for (int gz = 0; gz < grid; gz++) {
            float tz = (float) gz / (grid - 1);
            float z = -span + tz * 2f * span;
            for (int gx = 0; gx < grid; gx++) {
                float tx = (float) gx / (grid - 1);
                float x = -span + tx * 2f * span;
                double ell = Math.hypot(x / 118.0, z / 124.0);
                boolean gradedZone = ell <= 1.05
                        || (x >= -170 && x <= 115 && z >= 100 && z <= 245) // SW Ground-2 & Parking graded flat
                        || (x >= -55 && x <= 55 && z <= -100)              // North Main Gate Approach
                        || (x >= 100 && z >= -110 && z <= 125);            // East Plaza, Lake & Airport Road
                double y = -0.15;
                if (!gradedZone) {
                    double blend = smoothstep(1.05, 1.38, ell);
                    double hill = 7.5 * Math.sin(x * 0.020) * Math.cos(z * 0.019)
                            + 6.2 * Math.cos((x - z) * 0.016) + 3.5;
                    double westBias = x < -65 ? Math.min(16.0, (-x - 65) * 0.16) : 0.0;
                    double edgeFade = smoothstep(span * 0.92, span * 0.56, Math.hypot(x, z));
                    y = -0.15 + blend * Math.max(0.0, hill + westBias) * edgeFade;
                }
                b.addVertex(x, (float) y, z, tx, tz);
            }
        }
        for (int gz = 0; gz < grid - 1; gz++) {
            for (int gx = 0; gx < grid - 1; gx++) {
                int p0 = gz * grid + gx;
                b.addGridQuadFaces(p0, p0 + 1, p0 + grid, p0 + grid + 1);
            }
        }
        return b.buildSmooth();
    }

    /** Compact low-poly 3D exterior landmarks from Bashat Architects master plan (Gate-01 arch, SW Indoor Practice Pavilion). */
    private static Group buildExteriorMasterPlanStructures() {
        Group g = new Group();
        PhongMaterial steelMat = new PhongMaterial(Color.rgb(98, 108, 124));
        PhongMaterial canopyMat = new PhongMaterial(ThemeTokens.TENSILE_CANOPY);
        PhongMaterial trimMat = new PhongMaterial(ThemeTokens.ARCH_TRIM);

        // Main Gate-01 Ceremonial Arch Canopy (North Arrival Plaza)
        for (double gx : new double[]{-9.0, 9.0}) {
            Cylinder col = new Cylinder(0.45, 6.2, 10);
            col.setTranslateX(gx);
            col.setTranslateY(3.1);
            col.setTranslateZ(-120.0);
            col.setMaterial(steelMat);
            g.getChildren().add(col);
        }
        MeshView gateCanopy = new MeshView(createEllipticalWingRoofMesh(13.5, 4.5, 5.8, 7.6));
        gateCanopy.setTranslateZ(-120.0);
        gateCanopy.setMaterial(canopyMat);
        gateCanopy.setCullFace(CullFace.NONE);
        g.getChildren().add(gateCanopy);

        // SW Indoor Practice Pavilion beside Outer Practice Ground (Ground 2)
        MeshView practiceRoof = new MeshView(createEllipticalWingRoofMesh(16.0, 7.5, 4.8, 7.2));
        practiceRoof.setTranslateX(-146.0);
        practiceRoof.setTranslateZ(134.0);
        practiceRoof.setRotationAxis(Rotate.Y_AXIS);
        practiceRoof.setRotate(32.0);
        practiceRoof.setMaterial(canopyMat);
        practiceRoof.setCullFace(CullFace.NONE);

        MeshView practiceBody = new MeshView(createRoundedStadiumLoopMesh(14.5, 5.8, 0.0, 4.8, 20));
        practiceBody.setTranslateX(-146.0);
        practiceBody.setTranslateZ(134.0);
        practiceBody.setRotationAxis(Rotate.Y_AXIS);
        practiceBody.setRotate(32.0);
        practiceBody.setMaterial(trimMat);
        practiceBody.setCullFace(CullFace.NONE);

        // Eastern Turnstile Entrance Canopy
        MeshView eastGate = new MeshView(createConicalTensileBayMesh(5.5, 5.5, 2.8));
        eastGate.setTranslateX(104.0);
        eastGate.setTranslateY(4.8);
        eastGate.setTranslateZ(-6.0);
        eastGate.setMaterial(canopyMat);
        eastGate.setCullFace(CullFace.NONE);

        g.getChildren().addAll(practiceRoof, practiceBody, eastGate);
        return g;
    }

    private static Group buildOuterStadiumConcourseShell() {
        Group g = new Group();
        PhongMaterial shellMat = new PhongMaterial();
        shellMat.setDiffuseMap(createConcreteGrainTexture(128, Color.rgb(34, 38, 46)));
        PhongMaterial ribMat = new PhongMaterial(Color.rgb(56, 62, 74));

        MeshView eastOuterWall = new MeshView(createCurvedRibbonMesh(-60, 62, 92.5, 100.5, 0.0, 10.6, 44, false, 1f));
        eastOuterWall.setMaterial(shellMat);
        eastOuterWall.setCullFace(CullFace.NONE);

        MeshView swOuterWall = new MeshView(createCurvedRibbonMesh(115, 174, 83.5, 91.0, 0.0, 6.8, 28, false, 1f));
        swOuterWall.setMaterial(shellMat);
        swOuterWall.setCullFace(CullFace.NONE);

        MeshView eastDeck = new MeshView(createHorizontalRingMesh(-60, 62, 85.0, 92.8, 93.0, 100.8, 0.25, 44));
        eastDeck.setMaterial(ribMat);
        eastDeck.setCullFace(CullFace.NONE);

        MeshView swRimCap = new MeshView(createHorizontalRingMesh(115, 174, 78.5, 83.8, 86.0, 91.3, 6.8, 28));
        swRimCap.setMaterial(ribMat);
        swRimCap.setCullFace(CullFace.NONE);

        g.getChildren().addAll(eastOuterWall, swOuterWall, eastDeck, swRimCap);
        return g;
    }

    private static Group buildAllSteppedRiserStands() {
        Group g = new Group();
        PhongMaterial concreteRiserMat = new PhongMaterial();
        concreteRiserMat.setDiffuseMap(createConcreteGrainTexture(128, ThemeTokens.CONCRETE_RISER));

        PhongMaterial upperDeckMat = new PhongMaterial();
        upperDeckMat.setDiffuseMap(createConcreteGrainTexture(128, ThemeTokens.CONCRETE_UPPER));

        PhongMaterial grassStepMat = new PhongMaterial(ThemeTokens.GREEN_GALLERY_TURF);
        PhongMaterial railMat = new PhongMaterial(Color.rgb(142, 150, 164));
        PhongMaterial glassRailMat = new PhongMaterial(Color.rgb(108, 138, 168, 0.45));
        glassRailMat.setSpecularColor(Color.WHITE);

        for (StandGeometrySpec spec : SylhetStadiumBlueprint.getStandSpecs()) {
            MeshView view = new MeshView(createSteppedRiserMesh(spec));
            view.setUserData("STAND_SURFACE");
            view.setCullFace(CullFace.NONE);
            if (spec.getCategory() == StandCategory.GREEN_GALLERY) {
                view.setMaterial(grassStepMat);
            } else if (spec.getYBase() > 6.0) {
                view.setMaterial(upperDeckMat);
            } else {
                view.setMaterial(concreteRiserMat);
            }
            g.getChildren().add(view);

            if (!spec.isLinearNorthWing() && spec.getCategory() != StandCategory.GREEN_GALLERY) {
                if (spec.getYBase() > 6.0) {
                    MeshView glassRail = new MeshView(createCurvedRibbonMesh(
                            spec.getDegStart(), spec.getDegEnd(),
                            spec.getRInnerX() - 0.75, spec.getRInnerZ() - 0.75,
                            spec.getYBase() + 0.05, spec.getYBase() + 0.65, 28, false, 1f));
                    glassRail.setMaterial(glassRailMat);
                    glassRail.setCullFace(CullFace.NONE);

                    MeshView topCap = new MeshView(createCurvedRibbonMesh(
                            spec.getDegStart(), spec.getDegEnd(),
                            spec.getRInnerX() - 0.75, spec.getRInnerZ() - 0.75,
                            spec.getYBase() + 0.65, spec.getYBase() + 0.75, 28, false, 1f));
                    topCap.setMaterial(railMat);
                    topCap.setCullFace(CullFace.NONE);
                    g.getChildren().addAll(glassRail, topCap);
                }

                for (double degEdge : new double[]{spec.getDegStart() - 0.85, spec.getDegEnd() + 0.85}) {
                    MeshView cheek = new MeshView(createSideCheekWallMesh(spec, degEdge));
                    cheek.setMaterial(spec.getYBase() > 6.0 ? upperDeckMat : concreteRiserMat);
                    cheek.setCullFace(CullFace.NONE);
                    g.getChildren().add(cheek);
                }
            }
        }
        return g;
    }

    public static TriangleMesh createSteppedRiserMesh(StandGeometrySpec spec) {
        MeshDataBuilder b = new MeshDataBuilder(true);
        int rows = spec.getRows();
        int segs = spec.isLinearNorthWing() ? 14 : 32;

        double depthStep = spec.isLinearNorthWing()
                ? Math.abs(spec.getROuterZ() - spec.getRInnerZ()) / Math.max(1, rows - 1)
                : Math.abs(spec.getROuterX() - spec.getRInnerX()) / Math.max(1, rows - 1);
        double halfTread = Math.max(0.60, depthStep * 0.51);

        for (int r = 0; r < rows; r++) {
            float yTop = (float) spec.treadY(r);
            float yBot = (float) Math.max(0.0, yTop - Math.max(0.95, spec.getStepRise() * 1.15));

            for (int s = 0; s < segs; s++) {
                double t0 = (double) s / segs;
                double t1 = (double) (s + 1) / segs;

                float x0f, z0f, x1f, z1f, x0b, z0b, x1b, z1b;
                if (spec.isLinearNorthWing()) {
                    double xA = spec.getXStart() - 1.0 + (spec.getXEnd() - spec.getXStart() + 2.0) * t0;
                    double xB = spec.getXStart() - 1.0 + (spec.getXEnd() - spec.getXStart() + 2.0) * t1;
                    double zCenter = spec.radialZ(r);
                    x0f = (float) xA; z0f = (float) (zCenter + halfTread);
                    x1f = (float) xB; z1f = (float) (zCenter + halfTread);
                    x0b = (float) xA; z0b = (float) (zCenter - halfTread);
                    x1b = (float) xB; z1b = (float) (zCenter - halfTread);
                } else {
                    double rad0 = Math.toRadians(spec.getDegStart() - 0.85 + (spec.getDegEnd() - spec.getDegStart() + 1.7) * t0);
                    double rad1 = Math.toRadians(spec.getDegStart() - 0.85 + (spec.getDegEnd() - spec.getDegStart() + 1.7) * t1);
                    double rxF = spec.radialX(r) - halfTread, rzF = spec.radialZ(r) - halfTread;
                    double rxB = spec.radialX(r) + halfTread, rzB = spec.radialZ(r) + halfTread;

                    x0f = (float) (rxF * Math.cos(rad0)); z0f = (float) (rzF * Math.sin(rad0));
                    x1f = (float) (rxF * Math.cos(rad1)); z1f = (float) (rzF * Math.sin(rad1));
                    x0b = (float) (rxB * Math.cos(rad0)); z0b = (float) (rzB * Math.sin(rad0));
                    x1b = (float) (rxB * Math.cos(rad1)); z1b = (float) (rzB * Math.sin(rad1));
                }

                b.addQuad(x0f, yTop, z0f, x1f, yTop, z1f, x1b, yTop, z1b, x0b, yTop, z0b);
                b.addQuad(x0f, yBot, z0f, x1f, yBot, z1f, x1f, yTop, z1f, x0f, yTop, z0f);
            }
        }
        return b.buildSmooth();
    }

    private static TriangleMesh createSideCheekWallMesh(StandGeometrySpec spec, double degEdge) {
        MeshDataBuilder b = new MeshDataBuilder(false);
        double rad = Math.toRadians(degEdge);
        double cos = Math.cos(rad), sin = Math.sin(rad);
        double yFloor = Math.max(0.0, spec.getYBase() - 1.2);
        int rows = spec.getRows();
        for (int r = 0; r < rows - 1; r++) {
            float x0 = (float) (spec.radialX(r) * cos);
            float z0 = (float) (spec.radialZ(r) * sin);
            float y0 = (float) spec.treadY(r);
            float x1 = (float) (spec.radialX(r + 1) * cos);
            float z1 = (float) (spec.radialZ(r + 1) * sin);
            float y1 = (float) spec.treadY(r + 1);
            b.addQuad(x0, (float) yFloor, z0, x1, (float) yFloor, z1, x1, y1, z1, x0, y0, z0);
        }
        return b.buildSmooth();
    }

    /**
     * North Grand Stand — curved smooth-shaded barrel-vault pavilion with glowing hospitality curtain glazing,
     * rear external structural drums, and compact 14m retractable sightscreen.
     */
    private static Group buildGrandStandNorth() {
        Group g = new Group();
        PhongMaterial concrete = new PhongMaterial();
        concrete.setDiffuseMap(createConcreteGrainTexture(128, ThemeTokens.ARCH_SHELL));
        PhongMaterial darkTrim = new PhongMaterial(ThemeTokens.ARCH_TRIM);

        Image glassImg = createPavilionGlassTexture(512, 128);
        PhongMaterial vipGlass = new PhongMaterial();
        vipGlass.setDiffuseMap(glassImg);
        vipGlass.setSelfIlluminationMap(glassImg);

        PhongMaterial vaultRoofMat = new PhongMaterial(ThemeTokens.GRAND_STAND_ROOF);
        vaultRoofMat.setSpecularColor(Color.rgb(220, 148, 126));

        // 1) Gently bowed rear architectural shell + rounded corner stair drums
        MeshView rearCurvedWall = new MeshView(createParabolicWallMesh(-48.0, 48.0, -94.2, -96.2, 0.0, 17.2, 28));
        rearCurvedWall.setMaterial(concrete);
        rearCurvedWall.setCullFace(CullFace.NONE);
        g.getChildren().add(rearCurvedWall);

        for (double endX : new double[]{-48.0, 48.0}) {
            Cylinder drum = new Cylinder(4.0, 17.4, 20);
            drum.setTranslateX(endX);
            drum.setTranslateY(8.7);
            drum.setTranslateZ(-94.8);
            drum.setMaterial(concrete);
            g.getChildren().add(drum);
        }

        // 2) Sleek compact chamfered North Sightscreen (14m x 4.6m — clean corner clearances)
        MeshView sightscreen = new MeshView(createBeveledScreenPanelMesh(14.0, 4.6, 0.55));
        sightscreen.setTranslateY(2.4);
        sightscreen.setTranslateZ(-75.2);
        sightscreen.setMaterial(darkTrim);
        g.getChildren().add(sightscreen);

        // 3) Warmly backlit VIP hospitality lounge glass curtain cleanly behind upper seats (-92.4)
        MeshView vipGlassArc = new MeshView(createParabolicWallMesh(-44.0, 44.0, -92.4, -93.6, 11.8, 16.6, 26));
        vipGlassArc.setMaterial(vipGlass);
        vipGlassArc.setCullFace(CullFace.NONE);
        g.getChildren().add(vipGlassArc);

        // 4) Smooth scalloped 11-vault barrel roof (smooth vertex normals, eave >= 17.2m at z=-86.2)
        MeshView vaultedRoof = new MeshView(createScallopedGrandStandRoofMesh(-48.5, 48.5, -86.2, -101.0, 17.2));
        vaultedRoof.setMaterial(vaultRoofMat);
        vaultedRoof.setCullFace(CullFace.NONE);
        g.getChildren().add(vaultedRoof);
        return g;
    }

    private static TriangleMesh createScallopedGrandStandRoofMesh(
            double xMin, double xMax, double zFront, double zBack, double baseY) {
        int uSegs = 66;
        int vSegs = 8;
        MeshDataBuilder b = new MeshDataBuilder(true);
        for (int iv = 0; iv <= vSegs; iv++) {
            float vt = (float) iv / vSegs;
            double zBase = zFront + (zBack - zFront) * vt;
            for (int iu = 0; iu <= uSegs; iu++) {
                float ut = (float) iu / uSegs;
                double x = xMin + (xMax - xMin) * ut;
                double phase = ut * 11.0 * Math.PI;
                double arch = Math.sin(phase);
                double smoothWave = 0.5 * (1.0 - Math.cos(2.0 * phase)); // smooth round vaults, zero sharp cusps!
                double centerLift = 1.0 + 0.45 * Math.exp(-Math.pow((ut - 0.5) * 4.0, 2));
                double slopeY = (1.0 - vt) * 1.4;
                double y = baseY + slopeY + (0.65 * Math.abs(arch) + 0.35 * smoothWave) * 1.9 * centerLift * Math.sin(Math.PI * Math.min(1.0, vt * 1.15 + 0.15));
                double zCurve = zBase + 1.8 * Math.exp(-Math.pow((ut - 0.5) * 3.0, 2)) * (1.0 - vt);
                b.addVertex((float) x, (float) y, (float) zCurve, ut, vt);
            }
        }
        int stride = uSegs + 1;
        for (int iv = 0; iv < vSegs; iv++) {
            for (int iu = 0; iu < uSegs; iu++) {
                int p0 = iv * stride + iu;
                b.addGridQuadFaces(p0, p0 + 1, p0 + stride, p0 + stride + 1);
            }
        }
        return b.buildSmooth();
    }

    /**
     * South Media Center — cohesive 3-tier elliptical stadium broadcast pavilion
     * with smooth rounded ends, warmly illuminated curtain-wall glass, concrete belt terraces,
     * and sleek airfoil wing roof (zero detached flaps or orange silos).
     */
    private static Group buildMediaCenterSouth() {
        Group g = new Group();
        PhongMaterial shellMat = new PhongMaterial();
        shellMat.setDiffuseMap(createConcreteGrainTexture(128, ThemeTokens.ARCH_SHELL));
        PhongMaterial darkTrim = new PhongMaterial(ThemeTokens.ARCH_TRIM);

        Image glassImg = createPavilionGlassTexture(512, 192);
        PhongMaterial glassMat = new PhongMaterial();
        glassMat.setDiffuseMap(glassImg);
        glassMat.setSelfIlluminationMap(glassImg);

        // 1) Compact 14m chamfered South Sightscreen
        MeshView sightWall = new MeshView(createBeveledScreenPanelMesh(14.0, 4.6, 0.55));
        sightWall.setTranslateY(2.4);
        sightWall.setTranslateZ(76.0);
        sightWall.setMaterial(darkTrim);
        g.getChildren().add(sightWall);

        // 2) Continuous closed stadium-pill concrete plinth + lower terrace + continuous rounded curtain wall
        MeshView plinth = new MeshView(createRoundedStadiumLoopMesh(22.0, 6.2, 0.0, 6.4, 36));
        plinth.setTranslateZ(84.5);
        plinth.setMaterial(shellMat);
        plinth.setCullFace(CullFace.NONE);

        MeshView glassLoop = new MeshView(createRoundedStadiumLoopMesh(21.2, 5.6, 6.4, 15.6, 36));
        glassLoop.setTranslateZ(84.5);
        glassLoop.setMaterial(glassMat);
        glassLoop.setCullFace(CullFace.NONE);

        MeshView midFascia = new MeshView(createRoundedStadiumLoopMesh(22.4, 6.4, 10.6, 11.4, 36));
        midFascia.setTranslateZ(84.5);
        midFascia.setMaterial(darkTrim);
        midFascia.setCullFace(CullFace.NONE);

        MeshView upperRoofTrim = new MeshView(createRoundedStadiumLoopMesh(23.2, 7.0, 15.6, 16.4, 36));
        upperRoofTrim.setTranslateZ(84.5);
        upperRoofTrim.setMaterial(shellMat);
        upperRoofTrim.setCullFace(CullFace.NONE);

        // 3) Sculpted smooth aerodynamic elliptical roof dome capping cleanly onto upperRoofTrim
        MeshView wingRoof = new MeshView(createEllipticalWingRoofMesh(25.0, 8.2, 16.2, 18.2));
        wingRoof.setTranslateZ(84.5);
        wingRoof.setMaterial(darkTrim);
        wingRoof.setCullFace(CullFace.NONE);

        g.getChildren().addAll(plinth, glassLoop, midFascia, upperRoofTrim, wingRoof);
        return g;
    }

    /**
     * Eastern Gallery & Club House tensile sails:
     * - Smooth vertex-normal pearl-ivory catenary sails at y = 19.3m
     * - Exterior rear pylons at r = 87.2/95.2 with curved overhead mast finials ONLY above crest (nothing pokes through canopy!).
     */
    private static Group buildEasternGalleryStructureAndTensileCanopies() {
        Group g = new Group();
        PhongMaterial steelRibMat = new PhongMaterial(Color.rgb(96, 106, 122));
        PhongMaterial tensileMat = new PhongMaterial(ThemeTokens.TENSILE_CANOPY);
        tensileMat.setSpecularColor(Color.rgb(255, 248, 232));

        int bays = 16;
        double degStart = -56.0;
        double degEnd = 58.0;
        for (int i = 0; i < bays; i++) {
            double deg = degStart + (degEnd - degStart) * ((i + 0.5) / bays);
            double rad = Math.toRadians(deg);

            double pierX = 88.2 * Math.cos(rad);
            double pierZ = 96.2 * Math.sin(rad);
            Cylinder rearPier = new Cylinder(0.42, 23.8, 12);
            rearPier.setTranslateX(pierX);
            rearPier.setTranslateY(11.9);
            rearPier.setTranslateZ(pierZ);
            rearPier.setMaterial(steelRibMat);

            double peakX = 85.0 * Math.cos(rad);
            double peakZ = 93.0 * Math.sin(rad);
            // Tension cable tying outer mast peak (y=23.6) cleanly to sail peak (y=23.3)
            Cylinder tieRod = new Cylinder(0.08, 3.6, 8);
            tieRod.setTranslateX((pierX + peakX) * 0.5);
            tieRod.setTranslateY(23.4);
            tieRod.setTranslateZ((pierZ + peakZ) * 0.5);
            tieRod.getTransforms().addAll(
                    new Rotate(90.0 - deg, Rotate.Y_AXIS),
                    new Rotate(84.0, Rotate.X_AXIS)
            );
            tieRod.setMaterial(steelRibMat);

            MeshView canopy = new MeshView(createConicalTensileBayMesh(7.6, 5.4, 4.0));
            canopy.setTranslateX(peakX);
            canopy.setTranslateY(19.3);
            canopy.setTranslateZ(peakZ);
            canopy.setRotationAxis(Rotate.Y_AXIS);
            canopy.setRotate(90.0 - deg);
            canopy.setMaterial(tensileMat);
            canopy.setCullFace(CullFace.NONE);

            g.getChildren().addAll(rearPier, tieRod, canopy);
        }
        return g;
    }

    /**
     * Smooth upper hillock crest behind Green Gallery row 6 (-168..-122 deg)
     * curving cleanly down onto outer Lakatura slopes so terraced rows 0..6 & lawn mats sit completely uncovered.
     */
    public static MeshView createGreenGalleryHillockMesh() {
        StandGeometrySpec greenSpec = SylhetStadiumBlueprint.getSpec(StandCategory.GREEN_GALLERY);
        int rings = 8;
        int segments = 32;
        double degStart = greenSpec.getDegStart() - 2.0;
        double degEnd = greenSpec.getDegEnd() + 2.0;
        MeshDataBuilder b = new MeshDataBuilder(true);

        double crestY = greenSpec.treadY(greenSpec.getRows() - 1);
        for (int r = 0; r < rings; r++) {
            double rt = (double) r / (rings - 1);
            double rx = greenSpec.getROuterX() + rt * 18.0;
            double rz = greenSpec.getROuterZ() + rt * 18.0;
            double y = (r == 0) ? crestY : crestY + 1.8 * Math.sin(rt * Math.PI) - rt * 3.2;
            for (int c = 0; c < segments; c++) {
                double ct = (double) c / (segments - 1);
                double rad = Math.toRadians(degStart + (degEnd - degStart) * ct);
                b.addVertex((float) (rx * Math.cos(rad)), (float) y, (float) (rz * Math.sin(rad)), (float) ct, (float) rt);
            }
        }
        for (int r = 0; r < rings - 1; r++) {
            for (int c = 0; c < segments - 1; c++) {
                int p0 = r * segments + c;
                b.addGridQuadFaces(p0, p0 + 1, p0 + segments, p0 + segments + 1);
            }
        }
        MeshView view = new MeshView(b.buildSmooth());
        PhongMaterial hillMat = new PhongMaterial(ThemeTokens.GREEN_GALLERY_TURF);
        hillMat.setDiffuseMap(createConcreteGrainTexture(128, ThemeTokens.GREEN_GALLERY_TURF));
        view.setMaterial(hillMat);
        view.setCullFace(CullFace.NONE);
        return view;
    }

    private static Group buildGreenGalleryAccents() {
        Group g = new Group();
        MeshView hillTent = new MeshView(createConicalTensileBayMesh(7.0, 6.8, 3.6));
        hillTent.setTranslateX(-80.0);
        hillTent.setTranslateY(17.8);
        hillTent.setTranslateZ(-59.5);
        hillTent.setMaterial(new PhongMaterial(ThemeTokens.TENSILE_CANOPY));
        hillTent.setCullFace(CullFace.NONE);
        g.getChildren().add(hillTent);

        PhongMaterial brickCurb = new PhongMaterial(Color.rgb(96, 62, 46));
        MeshView curbWall = new MeshView(createCurvedRibbonMesh(-168.0, -122.0, 66.5, 73.5, 0.0, 1.35, 30, false, 1f));
        curbWall.setMaterial(brickCurb);
        curbWall.setCullFace(CullFace.NONE);
        MeshView curbTop = new MeshView(createHorizontalRingMesh(-168.0, -122.0, 66.2, 67.6, 73.2, 74.6, 1.35, 30));
        curbTop.setMaterial(new PhongMaterial(ThemeTokens.ARCH_SHELL));
        curbTop.setCullFace(CullFace.NONE);

        g.getChildren().addAll(curbWall, curbTop);
        return g;
    }

    private static Group buildLakaturaFoliageClusters() {
        Group foliage = new Group();
        PhongMaterial leafDark = new PhongMaterial(Color.rgb(22, 58, 34));
        PhongMaterial leafMid = new PhongMaterial(Color.rgb(34, 82, 44));
        PhongMaterial leafRim = new PhongMaterial(Color.rgb(52, 104, 52));
        PhongMaterial trunkMat = new PhongMaterial(Color.rgb(66, 48, 36));

        double[][] ridgeTrees = {
                {-108, 13.5, -58, 5.5}, {-116, 14.0, -40, 6.8}, {-102, 13.2, -74, 5.0},
                {-98, 13.4, -90, 6.2}, {-124, 11.8, -18, 7.0}, {122, 4.8, -46, 5.8}
        };
        for (int i = 0; i < ridgeTrees.length; i++) {
            double tx = ridgeTrees[i][0], ty = ridgeTrees[i][1], tz = ridgeTrees[i][2], r = ridgeTrees[i][3];
            Cylinder trunk = new Cylinder(0.40, 4.0, 8);
            trunk.setTranslateX(tx);
            trunk.setTranslateY(ty + 1.8);
            trunk.setTranslateZ(tz);
            trunk.setMaterial(trunkMat);

            for (int lobe = 0; lobe < 3; lobe++) {
                double ang = lobe * 2.1 + i;
                Sphere crown = new Sphere(r * (0.85 - lobe * 0.14), 12);
                crown.setScaleY(0.68);
                crown.setScaleX(1.12);
                crown.setTranslateX(tx + Math.cos(ang) * r * 0.35);
                crown.setTranslateY(ty + 4.4 + lobe * 1.1);
                crown.setTranslateZ(tz + Math.sin(ang) * r * 0.35);
                crown.setMaterial(lobe == 0 ? leafDark : (lobe == 1 ? leafMid : leafRim));
                foliage.getChildren().add(crown);
            }
            foliage.getChildren().add(trunk);
        }
        return foliage;
    }

    private static Group buildWesternGalleryAndGiantScreen() {
        Group g = new Group();
        PhongMaterial screenFrame = new PhongMaterial(ThemeTokens.ARCH_TRIM);
        PhongMaterial steel = new PhongMaterial(Color.rgb(92, 100, 114));

        double degMin = 162.5;
        double degMax = 175.5;
        for (double degPylon : new double[]{164.5, 173.5}) {
            double pr = Math.toRadians(degPylon);
            Cylinder pylon = new Cylinder(0.45, 11.4, 12);
            pylon.setTranslateX(87.2 * Math.cos(pr));
            pylon.setTranslateY(5.7);
            pylon.setTranslateZ(94.6 * Math.sin(pr));
            pylon.setMaterial(steel);
            g.getChildren().add(pylon);
        }

        MeshView rearShell = new MeshView(createCurvedRibbonMesh(degMin, degMax, 87.2, 94.6, 8.8, 16.8, 12, false, 1f));
        rearShell.setMaterial(screenFrame);
        rearShell.setCullFace(CullFace.NONE);

        MeshView topHood = new MeshView(createHorizontalRingMesh(degMin, degMax, 85.8, 87.6, 93.2, 95.0, 16.8, 12));
        topHood.setMaterial(screenFrame);
        topHood.setCullFace(CullFace.NONE);

        PhongMaterial ledMat = new PhongMaterial();
        Image screenImg = createGiantScreenTexture(640, 220, "BPL T20 · Sylhet Strikers vs Rangpur Riders");
        ledMat.setDiffuseMap(screenImg);
        ledMat.setSelfIlluminationMap(screenImg);

        MeshView screenFace = new MeshView(createCurvedRibbonMesh(degMin + 0.5, degMax - 0.5, 86.2, 93.6, 9.2, 16.4, 12, false, 1.0f));
        screenFace.setMaterial(ledMat);
        screenFace.setCullFace(CullFace.NONE);

        g.getChildren().addAll(rearShell, topHood, screenFace);
        return g;
    }

    private static Group buildScrollingLedRibbons(List<MeshView> scrollingRibbonsOut) {
        Group g = new Group();
        Image bannerImg = createLedBannerTexture(
                4096, 128,
                "SYLHET INTERNATIONAL CRICKET STADIUM   ·   GRAND STAND ৳2,000   ·   CLUB HOUSE ৳500–৳600   ·   SHAHEED ABU SAYED ৳250   ·   GREEN GALLERY ৳200");
        PhongMaterial ribbonMat = new PhongMaterial();
        ribbonMat.setDiffuseMap(bannerImg);
        ribbonMat.setSelfIlluminationMap(bannerImg);

        // Positive U progression (flipU = false) reads left-to-right smoothly from inside the bowl
        MeshView perimeterRibbon = new MeshView(createCurvedRibbonMesh(0, 360, 63.2, 71.2, 0.05, 0.90, 72, false, 9.0f));
        perimeterRibbon.setMaterial(ribbonMat);
        perimeterRibbon.setCullFace(CullFace.NONE);

        MeshView upperFasciaRibbon = new MeshView(createCurvedRibbonMesh(-56, 59, 76.6, 84.6, 8.45, 9.40, 36, false, 3.0f));
        upperFasciaRibbon.setMaterial(ribbonMat);
        upperFasciaRibbon.setCullFace(CullFace.NONE);

        MeshView northWestRibbon = new MeshView(createLinearRibbonMesh(-45, -13, -84.4, 7.65, 8.55));
        northWestRibbon.setMaterial(ribbonMat);
        northWestRibbon.setCullFace(CullFace.NONE);

        MeshView northEastRibbon = new MeshView(createLinearRibbonMesh(13, 45, -84.4, 7.65, 8.55));
        northEastRibbon.setMaterial(ribbonMat);
        northEastRibbon.setCullFace(CullFace.NONE);

        // Solid matte rear cabinets behind LED ribbons so spectators see dark steel housing, never mirrored back-faces
        PhongMaterial ledBackMat = new PhongMaterial(ThemeTokens.ARCH_TRIM);
        MeshView perimeterBack = new MeshView(createCurvedRibbonMesh(0, 360, 63.38, 71.38, 0.04, 0.92, 72, false, 1.0f));
        perimeterBack.setMaterial(ledBackMat);
        perimeterBack.setCullFace(CullFace.NONE);

        MeshView upperFasciaBack = new MeshView(createCurvedRibbonMesh(-56, 59, 76.78, 84.78, 8.43, 9.42, 36, false, 1.0f));
        upperFasciaBack.setMaterial(ledBackMat);
        upperFasciaBack.setCullFace(CullFace.NONE);

        scrollingRibbonsOut.add(perimeterRibbon);
        scrollingRibbonsOut.add(upperFasciaRibbon);
        scrollingRibbonsOut.add(northWestRibbon);
        scrollingRibbonsOut.add(northEastRibbon);

        g.getChildren().addAll(
                perimeterBack, upperFasciaBack,
                perimeterRibbon, upperFasciaRibbon, northWestRibbon, northEastRibbon);
        return g;
    }

    public static Group buildFloodlightTowers() {
        Group towers = new Group();
        PhongMaterial mastMat = new PhongMaterial(Color.rgb(122, 130, 144));
        PhongMaterial collarMat = new PhongMaterial(Color.rgb(66, 74, 86));
        PhongMaterial headShellMat = new PhongMaterial(Color.rgb(36, 42, 54));
        PhongMaterial bulbMat = new PhongMaterial(Color.rgb(255, 248, 224));
        bulbMat.setSelfIlluminationMap(createLedBannerTexture(64, 64, " "));

        Image haloImg = createFloodlightHaloTexture(128);
        PhongMaterial haloMat = new PhongMaterial();
        haloMat.setDiffuseMap(haloImg);
        haloMat.setSelfIlluminationMap(haloImg);

        for (double[] spec : SylhetStadiumBlueprint.FLOODLIGHT_TOWERS) {
            Group tower = new Group();
            double x = spec[0], yBase = spec[1], z = spec[2], height = spec[3];

            double segH = height / 3.0;
            for (int t = 0; t < 3; t++) {
                double rad = 1.05 - t * 0.25;
                Cylinder shaft = new Cylinder(rad, segH + 0.2, 12);
                shaft.setTranslateX(x);
                shaft.setTranslateY(yBase + segH * (t + 0.5));
                shaft.setTranslateZ(z);
                shaft.setMaterial(mastMat);
                tower.getChildren().add(shaft);

                Cylinder ring = new Cylinder(rad + 0.24, 0.35, 14);
                ring.setTranslateX(x);
                ring.setTranslateY(yBase + segH * (t + 1));
                ring.setTranslateZ(z);
                ring.setMaterial(collarMat);
                tower.getChildren().add(ring);
            }

            Group head = new Group();
            head.setTranslateX(x);
            head.setTranslateY(yBase + height + 1.4);
            head.setTranslateZ(z);
            double yawToCenter = Math.toDegrees(Math.atan2(-x, -z));
            head.getTransforms().addAll(
                    new Rotate(yawToCenter, Rotate.Y_AXIS),
                    new Rotate(-18.0, Rotate.X_AXIS)
            );

            Cylinder shroud = new Cylinder(4.8, 0.75, 18);
            shroud.setRotationAxis(Rotate.X_AXIS);
            shroud.setRotate(90.0);
            shroud.setScaleY(0.68);
            shroud.setMaterial(headShellMat);
            head.getChildren().add(shroud);

            for (int r = -1; r <= 1; r++) {
                for (int c = -2; c <= 2; c++) {
                    if (Math.abs(r) == 1 && Math.abs(c) == 2) continue;
                    Cylinder emitter = new Cylinder(0.48, 0.24, 10);
                    emitter.setRotationAxis(Rotate.X_AXIS);
                    emitter.setRotate(90.0);
                    emitter.setTranslateX(c * 1.45);
                    emitter.setTranslateY(r * 1.15);
                    emitter.setTranslateZ(0.36);
                    emitter.setMaterial(bulbMat);
                    head.getChildren().add(emitter);
                }
            }

            MeshView glowDisc = new MeshView(createVerticalQuadMesh(12.5, 9.5));
            glowDisc.setTranslateZ(0.55);
            glowDisc.setMaterial(haloMat);
            glowDisc.setCullFace(CullFace.NONE);
            glowDisc.setMouseTransparent(true);
            head.getChildren().add(glowDisc);

            tower.getChildren().add(head);
            towers.getChildren().add(tower);
        }
        return towers;
    }

    public static TriangleMesh createConicalTensileBayMesh(double halfWidth, double halfDepth, double peakHeight) {
        int rings = 4;
        int segs = 16;
        MeshDataBuilder b = new MeshDataBuilder(true);
        b.addVertex(0f, (float) peakHeight, 0f, 0.5f, 0.5f);

        for (int r = 1; r <= rings; r++) {
            double rt = (double) r / rings;
            double sag = peakHeight * Math.pow(1.0 - rt, 1.45);
            for (int s = 0; s < segs; s++) {
                double ang = 2.0 * Math.PI * s / segs;
                double scallop = (r == rings) ? -0.42 * Math.abs(Math.sin(2.0 * ang)) : 0.0;
                b.addVertex(
                        (float) (halfWidth * rt * Math.cos(ang)),
                        (float) (sag + scallop),
                        (float) (halfDepth * rt * Math.sin(ang)),
                        (float) (0.5 + 0.5 * rt * Math.cos(ang)),
                        (float) (0.5 + 0.5 * rt * Math.sin(ang)));
            }
        }
        for (int s = 0; s < segs; s++) {
            int p1 = 1 + s, p2 = 1 + (s + 1) % segs;
            b.addTri(0, p2, p1);
        }
        for (int r = 1; r < rings; r++) {
            int r0 = 1 + (r - 1) * segs;
            int r1 = 1 + r * segs;
            for (int s = 0; s < segs; s++) {
                int ns = (s + 1) % segs;
                b.addGridQuadFaces(r0 + s, r0 + ns, r1 + s, r1 + ns);
            }
        }
        return b.buildSmooth();
    }

    // ---- Smooth Procedural Geometry & Normal Builders ----

    private static TriangleMesh createParabolicWallMesh(
            double x0, double x1, double zEnds, double zCenter, double yBot, double yTop, int segs) {
        MeshDataBuilder b = new MeshDataBuilder(false);
        for (int i = 0; i <= segs; i++) {
            float t = (float) i / segs;
            double x = x0 + (x1 - x0) * t;
            double z = zEnds + (zCenter - zEnds) * Math.sin(Math.PI * t);
            b.addVertex((float) x, (float) yTop, (float) z, t, 0f);
            b.addVertex((float) x, (float) yBot, (float) z, t, 1f);
        }
        for (int i = 0; i < segs; i++) {
            int p0 = i * 2;
            b.addGridQuadFaces(p0, p0 + 2, p0 + 1, p0 + 3);
        }
        return b.buildSmooth();
    }

    /** Closed rounded stadium-pill loop wall for Media Center pavilion levels. */
    private static TriangleMesh createRoundedStadiumLoopMesh(
            double halfFlatW, double endRadius, double yBot, double yTop, int segs) {
        MeshDataBuilder b = new MeshDataBuilder(false);
        double flatHalf = Math.max(2.0, halfFlatW - endRadius);
        for (int i = 0; i <= segs; i++) {
            double t = (double) i / segs;
            double ang = 2.0 * Math.PI * t;
            double cos = Math.cos(ang);
            double sin = Math.sin(ang);
            double cx = (cos >= 0 ? 1.0 : -1.0) * flatHalf + endRadius * cos;
            double cz = endRadius * sin;
            b.addVertex((float) cx, (float) yTop, (float) cz, (float) (t * 2.0), 0f);
            b.addVertex((float) cx, (float) yBot, (float) cz, (float) (t * 2.0), 1f);
        }
        for (int i = 0; i < segs; i++) {
            int p0 = i * 2;
            b.addGridQuadFaces(p0, p0 + 2, p0 + 1, p0 + 3);
        }
        return b.buildSmooth();
    }

    private static TriangleMesh createEllipticalWingRoofMesh(double halfW, double halfD, double yEdge, double yCrown) {
        int rings = 4;
        int segs = 28;
        MeshDataBuilder b = new MeshDataBuilder(true);
        b.addVertex(0f, (float) yCrown, 0f, 0.5f, 0.5f);
        for (int r = 1; r <= rings; r++) {
            double rt = (double) r / rings;
            double y = yCrown - (yCrown - yEdge) * rt * rt;
            for (int s = 0; s < segs; s++) {
                double a = 2.0 * Math.PI * s / segs;
                float x = (float) (halfW * rt * Math.cos(a));
                float z = (float) (halfD * rt * Math.sin(a) * (1.0 - 0.12 * Math.abs(Math.cos(a))));
                b.addVertex(x, (float) y, z, (float) (0.5 + 0.5 * rt * Math.cos(a)), (float) (0.5 + 0.5 * rt * Math.sin(a)));
            }
        }
        for (int s = 0; s < segs; s++) {
            b.addTri(0, 1 + (s + 1) % segs, 1 + s);
        }
        for (int r = 1; r < rings; r++) {
            int r0 = 1 + (r - 1) * segs, r1 = 1 + r * segs;
            for (int s = 0; s < segs; s++) {
                int ns = (s + 1) % segs;
                b.addGridQuadFaces(r0 + s, r0 + ns, r1 + s, r1 + ns);
            }
        }
        return b.buildSmooth();
    }

    private static TriangleMesh createLightBeamConeMesh(double rTop, double rBot, double length) {
        TriangleMesh mesh = new TriangleMesh();
        int segs = 12;
        for (int i = 0; i <= segs; i++) {
            double a = 2.0 * Math.PI * i / segs;
            float c = (float) Math.cos(a), s = (float) Math.sin(a);
            mesh.getPoints().addAll((float) (rTop * c), (float) (length * 0.5), (float) (rTop * s));
            mesh.getPoints().addAll((float) (rBot * c), (float) (-length * 0.5), (float) (rBot * s));
            mesh.getTexCoords().addAll((float) i / segs, 0f, (float) i / segs, 1f);
        }
        for (int i = 0; i < segs; i++) {
            int p0 = i * 2, p1 = p0 + 1, p2 = p0 + 2, p3 = p0 + 3;
            mesh.getFaces().addAll(p0, p0, p1, p1, p2, p2);
            mesh.getFaces().addAll(p2, p2, p1, p1, p3, p3);
        }
        return mesh;
    }

    private static TriangleMesh createBeveledScreenPanelMesh(double width, double height, double depth) {
        MeshDataBuilder b = new MeshDataBuilder(false);
        float hw = (float) (width * 0.5), hh = (float) (height * 0.5), hd = (float) (depth * 0.5);
        float c = 0.45f;
        float[] px = {-hw + c, hw - c, hw, hw, hw - c, -hw + c, -hw, -hw};
        float[] py = {hh, hh, hh - c, -hh + c, -hh, -hh, -hh + c, hh - c};
        for (int i = 0; i < 8; i++) {
            int j = (i + 1) % 8;
            b.addQuad(px[i], py[i], hd, px[j], py[j], hd, px[j], py[j], -hd, px[i], py[i], -hd);
            b.addTriPts(0f, 0f, hd, px[i], py[i], hd, px[j], py[j], hd);
            b.addTriPts(0f, 0f, -hd, px[j], py[j], -hd, px[i], py[i], -hd);
        }
        return b.buildSmooth();
    }

    private static TriangleMesh createHorizontalRingMesh(
            double degStart, double degEnd,
            double rxInner, double rxOuter, double rzInner, double rzOuter,
            double y, int segments) {
        MeshDataBuilder b = new MeshDataBuilder(true);
        for (int i = 0; i <= segments; i++) {
            double t = (double) i / segments;
            double rad = Math.toRadians(degStart + (degEnd - degStart) * t);
            b.addVertex((float) (rxInner * Math.cos(rad)), (float) y, (float) (rzInner * Math.sin(rad)), (float) t, 0f);
            b.addVertex((float) (rxOuter * Math.cos(rad)), (float) y, (float) (rzOuter * Math.sin(rad)), (float) t, 1f);
        }
        for (int i = 0; i < segments; i++) {
            int p0 = i * 2;
            b.addGridQuadFaces(p0, p0 + 1, p0 + 2, p0 + 3);
        }
        return b.buildSmooth();
    }

    private static TriangleMesh createCurvedRibbonMesh(
            double degStart, double degEnd, double rx, double rz,
            double yBot, double yTop, int segments, boolean flipU, float repeats) {
        TriangleMesh mesh = new TriangleMesh();
        for (int i = 0; i <= segments; i++) {
            double t = (double) i / segments;
            double rad = Math.toRadians(degStart + (degEnd - degStart) * t);
            float x = (float) (rx * Math.cos(rad));
            float z = (float) (rz * Math.sin(rad));
            float u = (float) ((flipU ? (1.0 - t) : t) * repeats);
            mesh.getPoints().addAll(x, (float) yTop, z);
            mesh.getPoints().addAll(x, (float) yBot, z);
            mesh.getTexCoords().addAll(u, 0f, u, 1f);
        }
        for (int i = 0; i < segments; i++) {
            int p0 = i * 2, p1 = p0 + 1, p2 = p0 + 2, p3 = p0 + 3;
            mesh.getFaces().addAll(p0, p0, p1, p1, p2, p2);
            mesh.getFaces().addAll(p2, p2, p1, p1, p3, p3);
        }
        return mesh;
    }

    private static TriangleMesh createLinearRibbonMesh(double x0, double x1, double z, double yBot, double yTop) {
        TriangleMesh mesh = new TriangleMesh();
        mesh.getPoints().addAll(
                (float) x0, (float) yTop, (float) z,
                (float) x0, (float) yBot, (float) z,
                (float) x1, (float) yTop, (float) z,
                (float) x1, (float) yBot, (float) z
        );
        mesh.getTexCoords().addAll(0f, 0f, 0f, 1f, 1.5f, 0f, 1.5f, 1f);
        mesh.getFaces().addAll(0, 0, 1, 1, 2, 2, 2, 2, 1, 1, 3, 3);
        return mesh;
    }

    private static TriangleMesh createVerticalQuadMesh(double width, double height) {
        TriangleMesh mesh = new TriangleMesh();
        float hw = (float) (width * 0.5), hh = (float) (height * 0.5);
        mesh.getPoints().addAll(-hw, hh, 0f, -hw, -hh, 0f, hw, hh, 0f, hw, -hh, 0f);
        mesh.getTexCoords().addAll(0f, 0f, 0f, 1f, 1f, 0f, 1f, 1f);
        mesh.getFaces().addAll(0, 0, 1, 1, 2, 2, 2, 2, 1, 1, 3, 3);
        return mesh;
    }

    private static double smoothstep(double edge0, double edge1, double x) {
        double t = Math.max(0.0, Math.min(1.0, (x - edge0) / (edge1 - edge0)));
        return t * t * (3.0 - 2.0 * t);
    }

    /** Utility building indexed smooth-normal meshes using VertexFormat.POINT_NORMAL_TEXCOORD. */
    private static final class MeshDataBuilder {
        private final boolean ensureUpwardY;
        private final List<Float> pts = new ArrayList<>();
        private final List<Float> uvs = new ArrayList<>();
        private final List<Integer> triVerts = new ArrayList<>();

        MeshDataBuilder(boolean ensureUpwardY) {
            this.ensureUpwardY = ensureUpwardY;
        }

        void addVertex(float x, float y, float z, float u, float v) {
            pts.add(x); pts.add(y); pts.add(z);
            uvs.add(u); uvs.add(v);
        }

        void addTri(int a, int b, int c) {
            triVerts.add(a); triVerts.add(b); triVerts.add(c);
        }

        void addGridQuadFaces(int p00, int p10, int p01, int p11) {
            addTri(p00, p01, p10);
            addTri(p10, p01, p11);
        }

        void addQuad(float x0, float y0, float z0, float x1, float y1, float z1,
                     float x2, float y2, float z2, float x3, float y3, float z3) {
            int base = pts.size() / 3;
            addVertex(x0, y0, z0, 0f, 0f);
            addVertex(x1, y1, z1, 1f, 0f);
            addVertex(x2, y2, z2, 1f, 1f);
            addVertex(x3, y3, z3, 0f, 1f);
            addTri(base, base + 1, base + 2);
            addTri(base, base + 2, base + 3);
        }

        void addTriPts(float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2) {
            int base = pts.size() / 3;
            addVertex(x0, y0, z0, 0f, 0f);
            addVertex(x1, y1, z1, 1f, 0f);
            addVertex(x2, y2, z2, 0.5f, 1f);
            addTri(base, base + 1, base + 2);
        }

        void addLoftedTubeRing(float bx, float by, float bz, float rBot,
                               float tx, float ty, float tz, float rTop, int segs) {
            int base = pts.size() / 3;
            for (int i = 0; i <= segs; i++) {
                double a = 2.0 * Math.PI * i / segs;
                float c = (float) Math.cos(a), s = (float) Math.sin(a);
                addVertex(bx + rBot * c, by, bz + rBot * s, (float) i / segs, 1f);
                addVertex(tx + rTop * c, ty, tz + rTop * s, (float) i / segs, 0f);
            }
            for (int i = 0; i < segs; i++) {
                int p = base + i * 2;
                addGridQuadFaces(p, p + 2, p + 1, p + 3);
            }
        }

        void addRoundedLoftSlab(float[] zSlices, float[] xRadii, float[] yTops, float[] yBots, int xSegs) {
            for (int iz = 0; iz < zSlices.length - 1; iz++) {
                for (int ix = 0; ix < xSegs; ix++) {
                    float u0 = -1f + 2f * ix / xSegs, u1 = -1f + 2f * (ix + 1) / xSegs;
                    float x00 = u0 * xRadii[iz], x10 = u1 * xRadii[iz];
                    float x01 = u0 * xRadii[iz + 1], x11 = u1 * xRadii[iz + 1];
                    float drop0 = 0.018f * u0 * u0, drop1 = 0.018f * u1 * u1;
                    addQuad(x00, yTops[iz] - drop0, zSlices[iz], x10, yTops[iz] - drop1, zSlices[iz],
                            x11, yTops[iz + 1] - drop1, zSlices[iz + 1], x01, yTops[iz + 1] - drop0, zSlices[iz + 1]);
                    addQuad(x01, yBots[iz + 1], zSlices[iz + 1], x11, yBots[iz + 1], zSlices[iz + 1],
                            x10, yBots[iz], zSlices[iz], x00, yBots[iz], zSlices[iz]);
                }
                addQuad(-xRadii[iz], yBots[iz], zSlices[iz], -xRadii[iz], yTops[iz] - 0.018f, zSlices[iz],
                        -xRadii[iz + 1], yTops[iz + 1] - 0.018f, zSlices[iz + 1], -xRadii[iz + 1], yBots[iz + 1], zSlices[iz + 1]);
                addQuad(xRadii[iz + 1], yBots[iz + 1], zSlices[iz + 1], xRadii[iz + 1], yTops[iz + 1] - 0.018f, zSlices[iz + 1],
                        xRadii[iz], yTops[iz] - 0.018f, zSlices[iz], xRadii[iz], yBots[iz], zSlices[iz]);
            }
        }

        void addCurvedShell(int xSegs, int ySegs, float[] rowY, float[] rowW, float[] rowZ, float[] cupCurve, float thickness) {
            int frontBase = pts.size() / 3;
            for (int iy = 0; iy < ySegs; iy++) {
                for (int ix = 0; ix <= xSegs; ix++) {
                    float u = -1f + 2f * ix / xSegs;
                    addVertex(u * rowW[iy], rowY[iy], rowZ[iy] + cupCurve[iy] * u * u, (u + 1f) * 0.5f, (float) iy / (ySegs - 1));
                }
            }
            int backBase = pts.size() / 3;
            for (int iy = 0; iy < ySegs; iy++) {
                for (int ix = 0; ix <= xSegs; ix++) {
                    float u = -1f + 2f * ix / xSegs;
                    addVertex(u * rowW[iy], rowY[iy], rowZ[iy] + cupCurve[iy] * u * u - thickness, (u + 1f) * 0.5f, (float) iy / (ySegs - 1));
                }
            }
            int stride = xSegs + 1;
            for (int iy = 0; iy < ySegs - 1; iy++) {
                for (int ix = 0; ix < xSegs; ix++) {
                    int f0 = frontBase + iy * stride + ix;
                    addGridQuadFaces(f0, f0 + 1, f0 + stride, f0 + stride + 1);
                    int b0 = backBase + iy * stride + ix;
                    addGridQuadFaces(b0 + 1, b0, b0 + stride + 1, b0 + stride);
                }
            }
        }

        void addCurvedArmrest(float xCenter) {
            float[][] path = {
                    {xCenter, 0.24f, -0.15f},
                    {xCenter, 0.22f, -0.02f},
                    {xCenter, 0.19f, 0.13f},
                    {xCenter, 0.03f, 0.17f}
            };
            for (int i = 0; i < path.length - 1; i++) {
                float[] p = path[i], q = path[i + 1];
                addLoftedTubeRing(p[0], p[1], p[2], 0.026f, q[0], q[1], q[2], 0.024f, 6);
            }
        }

        TriangleMesh buildSmooth() {
            int nVerts = pts.size() / 3;
            float[] nx = new float[nVerts];
            float[] ny = new float[nVerts];
            float[] nz = new float[nVerts];

            for (int i = 0; i < triVerts.size(); i += 3) {
                int i0 = triVerts.get(i), i1 = triVerts.get(i + 1), i2 = triVerts.get(i + 2);
                float ax = pts.get(i1 * 3) - pts.get(i0 * 3);
                float ay = pts.get(i1 * 3 + 1) - pts.get(i0 * 3 + 1);
                float az = pts.get(i1 * 3 + 2) - pts.get(i0 * 3 + 2);
                float bx = pts.get(i2 * 3) - pts.get(i0 * 3);
                float by = pts.get(i2 * 3 + 1) - pts.get(i0 * 3 + 1);
                float bz = pts.get(i2 * 3 + 2) - pts.get(i0 * 3 + 2);

                float fx = ay * bz - az * by;
                float fy = az * bx - ax * bz;
                float fz = ax * by - ay * bx;
                if (ensureUpwardY && fy < 0f) {
                    fx = -fx; fy = -fy; fz = -fz;
                }
                nx[i0] += fx; ny[i0] += fy; nz[i0] += fz;
                nx[i1] += fx; ny[i1] += fy; nz[i1] += fz;
                nx[i2] += fx; ny[i2] += fy; nz[i2] += fz;
            }

            TriangleMesh mesh = new TriangleMesh(VertexFormat.POINT_NORMAL_TEXCOORD);
            float[] pArr = new float[pts.size()];
            for (int i = 0; i < pts.size(); i++) pArr[i] = pts.get(i);
            float[] nArr = new float[nVerts * 3];
            for (int v = 0; v < nVerts; v++) {
                float x = nx[v], y = ny[v], z = nz[v];
                float len = (float) Math.sqrt(x * x + y * y + z * z);
                if (len < 1e-6f) {
                    nArr[v * 3] = 0f; nArr[v * 3 + 1] = 1f; nArr[v * 3 + 2] = 0f;
                } else {
                    nArr[v * 3] = x / len; nArr[v * 3 + 1] = y / len; nArr[v * 3 + 2] = z / len;
                }
            }
            float[] tArr = new float[uvs.size()];
            for (int i = 0; i < uvs.size(); i++) tArr[i] = uvs.get(i);

            int[] fArr = new int[triVerts.size() * 3];
            for (int i = 0; i < triVerts.size(); i++) {
                int vi = triVerts.get(i);
                fArr[i * 3] = vi;
                fArr[i * 3 + 1] = vi;
                fArr[i * 3 + 2] = vi;
            }
            mesh.getPoints().addAll(pArr);
            mesh.getNormals().addAll(nArr);
            mesh.getTexCoords().addAll(tArr);
            mesh.getFaces().addAll(fArr);
            return mesh;
        }
    }
}
