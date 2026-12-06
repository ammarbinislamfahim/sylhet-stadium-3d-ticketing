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
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Architectural & Anime-Atmosphere SICS 3D geometry/texture factory:
 * - Curved swept pavilions, catenary tensile sails, scalloped parabolic roof arches, and elliptical seats
 * - Material-batched TriangleMeshes so weak GPUs render ~1,894 sculpted seats in <= 6 draw calls
 * - Painterly twilight/day sky dome, tea-estate horizon hills, and floodlight halos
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

    /**
     * Merges all ~1,894 curved ergonomic bucket seats into <= 6 material-batched MeshViews
     * for smooth frame rates on weak/integrated GPUs.
     */
    public static Map<SeatMaterialBucket, MeshView> buildBatchedSeatMeshes(
            List<Seat> seats, Map<SeatMaterialBucket, PhongMaterial> materials) {
        TriangleMesh chairTemplate = createSculptedSeatMesh();
        TriangleMesh matTemplate = createGreenGalleryMatMesh();

        float[] chairPts = new float[chairTemplate.getPoints().size()];
        chairTemplate.getPoints().toArray(chairPts);
        int[] chairFaces = new int[chairTemplate.getFaces().size()];
        chairTemplate.getFaces().toArray(chairFaces);

        float[] matPts = new float[matTemplate.getPoints().size()];
        matTemplate.getPoints().toArray(matPts);
        int[] matFaces = new int[matTemplate.getFaces().size()];
        matTemplate.getFaces().toArray(matFaces);

        Map<SeatMaterialBucket, List<Float>> bucketPts = new EnumMap<>(SeatMaterialBucket.class);
        Map<SeatMaterialBucket, List<Integer>> bucketFaces = new EnumMap<>(SeatMaterialBucket.class);
        for (SeatMaterialBucket b : SeatMaterialBucket.values()) {
            bucketPts.put(b, new ArrayList<>());
            bucketFaces.put(b, new ArrayList<>());
        }

        for (Seat s : seats) {
            SeatMaterialBucket bucket = bucketForSeat(s);
            boolean isGreen = StandCategory.GREEN_GALLERY.name().equals(s.getStandCode());
            float[] srcPts = isGreen ? matPts : chairPts;
            int[] srcFaces = isGreen ? matFaces : chairFaces;

            List<Float> dstPts = bucketPts.get(bucket);
            List<Integer> dstFaces = bucketFaces.get(bucket);
            int vertexOffset = dstPts.size() / 3;

            double rad = Math.atan2(-s.getPosX(), -s.getPosZ());
            float cos = (float) Math.cos(rad);
            float sin = (float) Math.sin(rad);
            float sx = (float) s.getPosX();
            float sy = (float) s.getPosY();
            float sz = (float) s.getPosZ();

            for (int i = 0; i < srcPts.length; i += 3) {
                float lx = srcPts[i];
                float ly = srcPts[i + 1];
                float lz = srcPts[i + 2];
                dstPts.add(sx + lx * cos + lz * sin);
                dstPts.add(sy + ly);
                dstPts.add(sz - lx * sin + lz * cos);
            }
            for (int i = 0; i < srcFaces.length; i += 2) {
                dstFaces.add(srcFaces[i] + vertexOffset);
                dstFaces.add(srcFaces[i + 1]);
            }
        }

        Map<SeatMaterialBucket, MeshView> result = new EnumMap<>(SeatMaterialBucket.class);
        for (SeatMaterialBucket b : SeatMaterialBucket.values()) {
            List<Float> pts = bucketPts.get(b);
            if (pts.isEmpty()) continue;
            TriangleMesh mesh = new TriangleMesh();
            mesh.getTexCoords().addAll(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f);
            float[] pArr = new float[pts.size()];
            for (int i = 0; i < pts.size(); i++) pArr[i] = pts.get(i);
            List<Integer> fList = bucketFaces.get(b);
            int[] fArr = new int[fList.size()];
            for (int i = 0; i < fList.size(); i++) fArr[i] = fList.get(i);
            mesh.getPoints().addAll(pArr);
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

    /** Creates an atmospheric anime-style sky dome (1 draw call) around the whole stadium valley. */
    public static MeshView buildAtmosphericSkyDome(LightingMode mode) {
        TriangleMesh sphere = new TriangleMesh();
        int uSteps = 32;
        int vSteps = 18;
        float radius = 380f;

        for (int iv = 0; iv <= vSteps; iv++) {
            float v = (float) iv / vSteps;
            double phi = Math.PI * v; // 0 = zenith (+Y), PI = nadir (-Y)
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
                // Inward winding for interior sky dome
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
            // Makoto Shinkai / anime twilight sky: deep star-cobalt zenith -> dusk plum -> warm apricot horizon
            g.setPaint(new GradientPaint(0, 0, new java.awt.Color(10, 14, 30),
                    0, height * 0.34f, new java.awt.Color(28, 34, 68)));
            g.fillRect(0, 0, width, (int) (height * 0.35f));

            g.setPaint(new GradientPaint(0, height * 0.34f, new java.awt.Color(28, 34, 68),
                    0, horizonY, new java.awt.Color(168, 94, 78)));
            g.fillRect(0, (int) (height * 0.34f), width, horizonY - (int) (height * 0.34f) + 2);

            g.setPaint(new GradientPaint(0, horizonY - 18, new java.awt.Color(232, 148, 86, 175),
                    0, horizonY + 12, new java.awt.Color(22, 30, 44)));
            g.fillRect(0, horizonY - 18, width, height - (horizonY - 18));

            // Backlit anime horizon cloud ribbons & faint stars in zenith
            g.setColor(new java.awt.Color(235, 240, 255, 160));
            for (int i = 0; i < 140; i++) {
                int sx = ((i * 197 + 43) * 7919) % width;
                int sy = 12 + ((i * 89 + 17) * 3571) % Math.max(1, (int) (height * 0.30));
                int sz = (i % 6 == 0) ? 2 : 1;
                g.fillOval(Math.abs(sx), sy, sz, sz);
            }
            for (int i = 0; i < 14; i++) {
                int cx = (i * 83) % width;
                int cy = horizonY - 36 - (i % 3) * 14;
                int cw = 110 + (i % 4) * 38;
                g.setColor(new java.awt.Color(248, 174, 114, 48));
                g.fillOval(cx, cy, cw, 22);
                g.setColor(new java.awt.Color(52, 46, 78, 88));
                g.fillOval(cx + 8, cy + 4, cw - 16, 14);
            }
        } else {
            // Luminous anime match-day cerulean sky + painterly sunlit cumulus cloudbanks
            g.setPaint(new GradientPaint(0, 0, new java.awt.Color(52, 118, 206),
                    0, horizonY, new java.awt.Color(196, 228, 248)));
            g.fillRect(0, 0, width, horizonY + 10);

            g.setColor(new java.awt.Color(168, 202, 224));
            g.fillRect(0, horizonY, width, height - horizonY);

            for (int i = 0; i < 16; i++) {
                int cx = (i * 79) % width;
                int cy = horizonY - 58 - (i % 3) * 16;
                g.setColor(new java.awt.Color(255, 255, 255, 170));
                g.fillOval(cx, cy, 94, 46);
                g.fillOval(cx + 38, cy - 14, 78, 52);
                g.fillOval(cx + 72, cy + 4, 84, 38);
                g.setColor(new java.awt.Color(208, 224, 244, 120));
                g.fillOval(cx + 12, cy + 20, 120, 26);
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
                    pw.setColor(x, y, Color.rgb(36, 42, 46).deriveColor(0, 1.0, grain, 1.0));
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
                double mod = (seam || vSeam) ? 0.89 : (0.95 + (hash / 255.0) * 0.09);
                pw.setColor(x, y, baseColor.deriveColor(0, 1.0, mod, 1.0));
            }
        }
        return img;
    }

    public static Image createTeaHillContourTexture(int size) {
        WritableImage img = new WritableImage(size, size);
        PixelWriter pw = img.getPixelWriter();
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                double contour = 0.5 + 0.5 * Math.sin(x * 0.22 + Math.sin(y * 0.14) * 2.2);
                int hash = ((x * 1640531513) ^ (y * 265443576)) & 0xFF;
                double shade = 0.86 + contour * 0.24 + (hash / 255.0) * 0.06;
                pw.setColor(x, y, ThemeTokens.TERRAIN_HILL.deriveColor(0, 1.0, shade, 1.0));
            }
        }
        return img;
    }

    public static Image createFloodlightHaloTexture(int size) {
        BufferedImage buf = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = buf.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        RadialGradientPaint rgp = new RadialGradientPaint(
                new Point2D.Float(size * 0.5f, size * 0.5f),
                size * 0.5f,
                new float[]{0.0f, 0.30f, 0.65f, 1.0f},
                new java.awt.Color[]{
                        new java.awt.Color(255, 248, 224, 210),
                        new java.awt.Color(255, 224, 152, 96),
                        new java.awt.Color(238, 178, 86, 28),
                        new java.awt.Color(238, 178, 86, 0)
                });
        g.setPaint(rgp);
        g.setComposite(AlphaComposite.Src);
        g.fillRect(0, 0, size, size);
        g.dispose();

        WritableImage out = new WritableImage(size, size);
        int[] argb = buf.getRGB(0, 0, size, size, null, 0, size);
        out.getPixelWriter().setPixels(0, 0, size, size, PixelFormat.getIntArgbInstance(), argb, 0, size);
        return out;
    }

    public static Image createLedBannerTexture(int width, int height, String message) {
        BufferedImage buf = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = buf.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        g.setColor(new java.awt.Color(9, 11, 15));
        g.fillRect(0, 0, width, height);

        g.setColor(new java.awt.Color(48, 54, 66));
        g.fillRect(0, 0, width, 2);
        g.fillRect(0, height - 2, width, 2);

        int fontSize = Math.max(15, (int) (height * 0.38));
        g.setFont(new Font("SansSerif", Font.BOLD, fontSize));
        int baseline = (height + fontSize) / 2 - Math.max(3, fontSize / 6);

        String text = message + "     ·     " + message + "     ·     ";
        int x = 24;
        for (int i = 0; i < text.length() && x < width - 20; i++) {
            char ch = text.charAt(i);
            if (ch == '৳' || Character.isDigit(ch)) {
                g.setColor(new java.awt.Color(238, 188, 72));
            } else if (ch == '·') {
                g.setColor(new java.awt.Color(115, 124, 140));
            } else {
                g.setColor(new java.awt.Color(224, 228, 235));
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
                0, 0, new java.awt.Color(10, 14, 20),
                width, height, new java.awt.Color(20, 26, 38));
        g.setPaint(gp);
        g.fillRect(0, 0, width, height);

        g.setColor(new java.awt.Color(218, 168, 52));
        g.drawRoundRect(6, 6, width - 12, height - 12, 16, 16);

        g.setColor(new java.awt.Color(238, 188, 72));
        g.setFont(new Font("SansSerif", Font.BOLD, height / 6));
        g.drawString("SYLHET INT'L CRICKET STADIUM", 24, height / 3);

        g.setColor(new java.awt.Color(240, 242, 246));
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

    /**
     * Smooth, rounded ergonomic injection-molded bucket stadium seat (zero sharp Lego cubes!):
     * octagonal flared pedestal, rounded waterfall seat cushion, curved wrap-around shell backrest,
     * and arched side bolsters.
     */
    public static TriangleMesh createSculptedSeatMesh() {
        TriangleMesh mesh = new TriangleMesh();
        List<Float> pts = new ArrayList<>();
        List<Integer> faces = new ArrayList<>();
        mesh.getTexCoords().addAll(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f);

        // 1) Round tapered steel pedestal tube + flared base flange
        appendLoftedTubeRing(pts, faces, 0f, -0.42f, -0.02f, 0.13f, 0f, -0.34f, -0.02f, 0.08f, 8);
        appendLoftedTubeRing(pts, faces, 0f, -0.34f, -0.02f, 0.08f, 0f, -0.06f, 0.00f, 0.09f, 8);

        // 2) Smooth rounded oval cushion with waterfall front edge
        float[] zSlices = {-0.20f, -0.09f, 0.04f, 0.17f, 0.25f, 0.28f};
        float[] xRadii = {0.20f, 0.25f, 0.26f, 0.25f, 0.22f, 0.17f};
        float[] yTops = {0.04f, 0.03f, 0.03f, 0.035f, 0.01f, -0.04f};
        float[] yBots = {-0.05f, -0.06f, -0.06f, -0.055f, -0.08f, -0.10f};
        appendRoundedLoftSlab(pts, faces, zSlices, xRadii, yTops, yBots, 6);

        // 3) Smooth double-curved ergonomic wrap-around backrest shell
        int xSegs = 6;
        int ySegs = 4;
        float[] rowY = {0.02f, 0.19f, 0.37f, 0.54f};
        float[] rowW = {0.24f, 0.25f, 0.24f, 0.20f};
        float[] rowZ = {-0.17f, -0.20f, -0.22f, -0.25f};
        float[] cupCurve = {0.06f, 0.07f, 0.065f, 0.05f};
        appendCurvedShell(pts, faces, xSegs, ySegs, rowY, rowW, rowZ, cupCurve, 0.052f);

        // 4) Smooth arched armrest tubes
        for (float side : new float[]{-1f, 1f}) {
            appendCurvedArmrest(pts, faces, side * 0.26f);
        }

        for (float f : pts) mesh.getPoints().addAll(f);
        for (int f : faces) mesh.getFaces().addAll(f);
        return mesh;
    }

    /** Smooth rounded lawn seat cushion pad for the Green Gallery embankment. */
    public static TriangleMesh createGreenGalleryMatMesh() {
        TriangleMesh mesh = new TriangleMesh();
        List<Float> pts = new ArrayList<>();
        List<Integer> faces = new ArrayList<>();
        mesh.getTexCoords().addAll(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f);

        float[] zSlices = {-0.30f, -0.16f, 0.0f, 0.16f, 0.30f};
        float[] xRadii = {0.28f, 0.38f, 0.41f, 0.38f, 0.28f};
        float[] yTops = {-0.26f, -0.24f, -0.23f, -0.24f, -0.26f};
        float[] yBots = {-0.40f, -0.40f, -0.40f, -0.40f, -0.40f};
        appendRoundedLoftSlab(pts, faces, zSlices, xRadii, yTops, yBots, 6);

        for (float f : pts) mesh.getPoints().addAll(f);
        for (int f : faces) mesh.getFaces().addAll(f);
        return mesh;
    }

    public static Group buildStaticArchitectureGroup(List<MeshView> scrollingLedRibbons) {
        Group root = new Group();
        root.getChildren().addAll(
                buildLandscapeAndPitch(),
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
        terrainMat.setDiffuseMap(createTeaHillContourTexture(128));
        terrain.setMaterial(terrainMat);
        terrain.setCullFace(CullFace.NONE);
        g.getChildren().add(terrain);

        // Smooth elliptical grass outfield
        Cylinder outfield = new Cylinder(1.0, 0.14, 84);
        outfield.setScaleX(SylhetStadiumBlueprint.FIELD_RADIUS_X + 4.5);
        outfield.setScaleZ(SylhetStadiumBlueprint.FIELD_RADIUS_Z + 4.5);
        outfield.setTranslateY(0.02);
        PhongMaterial turfMat = new PhongMaterial();
        turfMat.setDiffuseMap(createStripedOutfieldTexture(1024, 1024));
        outfield.setMaterial(turfMat);
        g.getChildren().add(outfield);

        // Smooth pitch square & 5 clay wickets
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
        TriangleMesh mesh = new TriangleMesh();
        int grid = 44;
        float span = 290f;
        for (int gz = 0; gz < grid; gz++) {
            float tz = (float) gz / (grid - 1);
            float z = -span + tz * 2f * span;
            for (int gx = 0; gx < grid; gx++) {
                float tx = (float) gx / (grid - 1);
                float x = -span + tx * 2f * span;
                double ell = Math.hypot(x / 96.0, z / 104.0);
                double y = -0.15;
                if (ell > 1.03) {
                    double blend = smoothstep(1.03, 1.48, ell);
                    double hill = 7.5 * Math.sin(x * 0.022) * Math.cos(z * 0.020)
                            + 6.8 * Math.cos((x - z) * 0.017) + 4.0;
                    double westBias = x < -65 ? Math.min(15.0, (-x - 65) * 0.16) : 0.0;
                    double edgeFade = smoothstep(span, span * 0.65, Math.hypot(x, z));
                    y = -0.15 + blend * Math.max(0.0, hill + westBias) * edgeFade;
                }
                mesh.getPoints().addAll(x, (float) y, z);
                mesh.getTexCoords().addAll(tx * 10f, tz * 10f);
            }
        }
        for (int gz = 0; gz < grid - 1; gz++) {
            for (int gx = 0; gx < grid - 1; gx++) {
                int p0 = gz * grid + gx;
                int p1 = p0 + 1;
                int p2 = (gz + 1) * grid + gx;
                int p3 = p2 + 1;
                mesh.getFaces().addAll(p0, p0, p2, p2, p1, p1);
                mesh.getFaces().addAll(p1, p1, p2, p2, p3, p3);
            }
        }
        return mesh;
    }

    private static Group buildOuterStadiumConcourseShell() {
        Group g = new Group();
        PhongMaterial shellMat = new PhongMaterial();
        shellMat.setDiffuseMap(createConcreteGrainTexture(128, Color.rgb(34, 38, 46)));
        PhongMaterial ribMat = new PhongMaterial(Color.rgb(56, 62, 74));

        MeshView eastOuterWall = new MeshView(createCurvedRibbonMesh(-60, 62, 92.5, 100.5, 0.0, 10.6, 44, false));
        eastOuterWall.setMaterial(shellMat);
        eastOuterWall.setCullFace(CullFace.NONE);

        MeshView swOuterWall = new MeshView(createCurvedRibbonMesh(115, 174, 83.5, 91.0, 0.0, 6.8, 28, false));
        swOuterWall.setMaterial(shellMat);
        swOuterWall.setCullFace(CullFace.NONE);

        MeshView eastDeck = new MeshView(createHorizontalRingMesh(-60, 62, 85.0, 92.8, 93.0, 100.8, 0.25, 44));
        eastDeck.setMaterial(ribMat);
        eastDeck.setCullFace(CullFace.NONE);

        // Smooth circular perimeter curb around the lower gallery bowl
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
        PhongMaterial railMat = new PhongMaterial(Color.rgb(138, 146, 160));
        PhongMaterial glassRailMat = new PhongMaterial(Color.rgb(112, 138, 162, 0.45));
        glassRailMat.setSpecularColor(Color.WHITE);

        for (StandGeometrySpec spec : SylhetStadiumBlueprint.getStandSpecs()) {
            MeshView view = new MeshView(createSteppedRiserMesh(spec));
            view.setCullFace(CullFace.NONE);
            if (spec.getCategory() == StandCategory.GREEN_GALLERY) {
                view.setMaterial(grassStepMat);
            } else if (spec.getYBase() > 6.0) {
                view.setMaterial(upperDeckMat);
            } else {
                view.setMaterial(concreteRiserMat);
            }
            g.getChildren().add(view);

            // Finished curved front & side balustrades on curved stands so corner seats never look cut off
            if (!spec.isLinearNorthWing() && spec.getCategory() != StandCategory.GREEN_GALLERY) {
                if (spec.getYBase() > 6.0) {
                    MeshView glassRail = new MeshView(createCurvedRibbonMesh(
                            spec.getDegStart(), spec.getDegEnd(),
                            spec.getRInnerX() - 0.75, spec.getRInnerZ() - 0.75,
                            spec.getYBase() + 0.05, spec.getYBase() + 0.65, 28, false));
                    glassRail.setMaterial(glassRailMat);
                    glassRail.setCullFace(CullFace.NONE);

                    MeshView topCap = new MeshView(createCurvedRibbonMesh(
                            spec.getDegStart(), spec.getDegEnd(),
                            spec.getRInnerX() - 0.75, spec.getRInnerZ() - 0.75,
                            spec.getYBase() + 0.65, spec.getYBase() + 0.75, 28, false));
                    topCap.setMaterial(railMat);
                    topCap.setCullFace(CullFace.NONE);
                    g.getChildren().addAll(glassRail, topCap);
                }

                // Closed tapered side cheek fascia at corner ends (degStart & degEnd)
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
        TriangleMesh mesh = new TriangleMesh();
        List<Float> pts = new ArrayList<>();
        List<Integer> faces = new ArrayList<>();
        mesh.getTexCoords().addAll(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f);

        int rows = spec.getRows();
        int segs = spec.isLinearNorthWing() ? 14 : 32;

        double depthStep = spec.isLinearNorthWing()
                ? Math.abs(spec.getROuterZ() - spec.getRInnerZ()) / Math.max(1, rows - 1)
                : Math.abs(spec.getROuterX() - spec.getRInnerX()) / Math.max(1, rows - 1);
        double halfTread = Math.max(0.65, depthStep * 0.56);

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
                    double zFront = zCenter + halfTread;
                    double zBack = zCenter - halfTread;
                    x0f = (float) xA; z0f = (float) zFront;
                    x1f = (float) xB; z1f = (float) zFront;
                    x0b = (float) xA; z0b = (float) zBack;
                    x1b = (float) xB; z1b = (float) zBack;
                } else {
                    double rad0 = Math.toRadians(spec.getDegStart() - 0.85 + (spec.getDegEnd() - spec.getDegStart() + 1.7) * t0);
                    double rad1 = Math.toRadians(spec.getDegStart() - 0.85 + (spec.getDegEnd() - spec.getDegStart() + 1.7) * t1);
                    double rxF = spec.radialX(r) - halfTread;
                    double rzF = spec.radialZ(r) - halfTread;
                    double rxB = spec.radialX(r) + halfTread;
                    double rzB = spec.radialZ(r) + halfTread;

                    x0f = (float) (rxF * Math.cos(rad0)); z0f = (float) (rzF * Math.sin(rad0));
                    x1f = (float) (rxF * Math.cos(rad1)); z1f = (float) (rzF * Math.sin(rad1));
                    x0b = (float) (rxB * Math.cos(rad0)); z0b = (float) (rzB * Math.sin(rad0));
                    x1b = (float) (rxB * Math.cos(rad1)); z1b = (float) (rzB * Math.sin(rad1));
                }

                addQuadToMesh(pts, faces, x0f, yTop, z0f, x1f, yTop, z1f, x1b, yTop, z1b, x0b, yTop, z0b);
                addQuadToMesh(pts, faces, x0f, yBot, z0f, x1f, yBot, z1f, x1f, yTop, z1f, x0f, yTop, z0f);
            }
        }

        for (float f : pts) mesh.getPoints().addAll(f);
        for (int f : faces) mesh.getFaces().addAll(f);
        return mesh;
    }

    /** Closes left/right radial edges of each stand block so corner seats rest inside a finished shell. */
    private static TriangleMesh createSideCheekWallMesh(StandGeometrySpec spec, double degEdge) {
        TriangleMesh mesh = new TriangleMesh();
        List<Float> pts = new ArrayList<>();
        List<Integer> faces = new ArrayList<>();
        mesh.getTexCoords().addAll(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f);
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
            addQuadToMesh(pts, faces, x0, (float) yFloor, z0, x1, (float) yFloor, z1, x1, y1, z1, x0, y0, z0);
        }
        for (float f : pts) mesh.getPoints().addAll(f);
        for (int f : faces) mesh.getFaces().addAll(f);
        return mesh;
    }

    /**
     * North Grand Stand — curved parabolic barrel-vault pavilion (no brick spine, no jagged triangle prisms),
     * raised high enough (eave >= 17.2m at z=-86.2) that upper back rows stay 100% clear in BLOCK_SELECT.
     */
    private static Group buildGrandStandNorth() {
        Group g = new Group();
        PhongMaterial concrete = new PhongMaterial();
        concrete.setDiffuseMap(createConcreteGrainTexture(128, ThemeTokens.ARCH_SHELL));
        PhongMaterial darkTrim = new PhongMaterial(ThemeTokens.ARCH_TRIM);
        PhongMaterial vipGlass = new PhongMaterial(Color.rgb(34, 50, 68, 0.88));
        vipGlass.setSpecularColor(Color.rgb(168, 196, 224));
        PhongMaterial vaultRoofMat = new PhongMaterial(ThemeTokens.GRAND_STAND_ROOF);
        vaultRoofMat.setSpecularColor(Color.rgb(210, 128, 108));

        // 1) Gently bowed rear architectural shell + twin rounded stair drums at ends (no harsh slab)
        MeshView rearCurvedWall = new MeshView(createParabolicWallMesh(-48.0, 48.0, -94.2, -96.2, 0.0, 16.8, 24));
        rearCurvedWall.setMaterial(concrete);
        rearCurvedWall.setCullFace(CullFace.NONE);
        g.getChildren().add(rearCurvedWall);

        for (double endX : new double[]{-48.0, 48.0}) {
            Cylinder drum = new Cylinder(4.2, 17.0, 16);
            drum.setTranslateX(endX);
            drum.setTranslateY(8.5);
            drum.setTranslateZ(-95.0);
            drum.setMaterial(concrete);
            g.getChildren().add(drum);
        }

        // 2) Chamfered matte North Sightscreen (18m wide so corners clear even wide mid-on sightlines)
        MeshView sightscreen = new MeshView(createBeveledScreenPanelMesh(18.0, 5.8, 0.65));
        sightscreen.setTranslateY(3.0);
        sightscreen.setTranslateZ(-75.2);
        sightscreen.setMaterial(darkTrim);
        g.getChildren().add(sightscreen);

        // 3) Bowed panoramic VIP curtain wall & slim cylindrical mullions
        MeshView vipGlassArc = new MeshView(createParabolicWallMesh(-44.0, 44.0, -91.8, -93.0, 11.4, 16.0, 22));
        vipGlassArc.setMaterial(vipGlass);
        vipGlassArc.setCullFace(CullFace.NONE);
        g.getChildren().add(vipGlassArc);

        for (int i = -10; i <= 10; i++) {
            double mx = i * 4.2;
            double mz = -91.8 - 1.2 * Math.cos(Math.PI * 0.5 * (mx / 44.0));
            Cylinder mullion = new Cylinder(0.16, 4.8, 8);
            mullion.setTranslateX(mx);
            mullion.setTranslateY(13.7);
            mullion.setTranslateZ(mz);
            mullion.setMaterial(darkTrim);
            g.getChildren().add(mullion);
        }

        // 4) Rear cantilevered cylindrical Y-columns strictly behind z=-92.4 (zero seat blocking)
        for (int side : new int[]{-1, 1}) {
            for (int c = 0; c < 4; c++) {
                double cx = side * (16.0 + c * 9.0);
                Cylinder col = new Cylinder(0.42, 16.8, 12);
                col.setTranslateX(cx);
                col.setTranslateY(8.4);
                col.setTranslateZ(-92.8);
                col.setMaterial(darkTrim);
                g.getChildren().add(col);
            }
        }

        // 5) Smooth scalloped 11-vault parabolic arched roof (underside eave at y >= 17.2m, z = -86.2..-101.0)
        MeshView vaultedRoof = new MeshView(createScallopedGrandStandRoofMesh(-48.5, 48.5, -86.2, -101.0, 17.2));
        vaultedRoof.setMaterial(vaultRoofMat);
        vaultedRoof.setCullFace(CullFace.NONE);
        g.getChildren().add(vaultedRoof);
        return g;
    }

    /**
     * Smooth 11-bay sinusoidal scalloped barrel-vault canopy rising higher at the central VIP crest.
     */
    private static TriangleMesh createScallopedGrandStandRoofMesh(
            double xMin, double xMax, double zFront, double zBack, double baseY) {
        TriangleMesh mesh = new TriangleMesh();
        int uSegs = 66; // 6 segments per arch bay across 11 bays
        int vSegs = 6;
        for (int iv = 0; iv <= vSegs; iv++) {
            float vt = (float) iv / vSegs;
            double zBase = zFront + (zBack - zFront) * vt;
            // Swept trailing edge curve
            for (int iu = 0; iu <= uSegs; iu++) {
                float ut = (float) iu / uSegs;
                double x = xMin + (xMax - xMin) * ut;
                double phase = ut * 11.0 * Math.PI;
                double arch = Math.abs(Math.sin(phase));
                double centerLift = 1.0 + 0.55 * Math.exp(-Math.pow((ut - 0.5) * 4.5, 2));
                // Gently tilt upward toward pitch front edge so canopy lifts above back rows cleanly
                double slopeY = (1.0 - vt) * 1.4;
                double y = baseY + slopeY + arch * 2.1 * centerLift * Math.sin(Math.PI * Math.min(1.0, vt * 1.15 + 0.15));
                double zCurve = zBase + 1.8 * Math.exp(-Math.pow((ut - 0.5) * 3.0, 2)) * (1.0 - vt);
                mesh.getPoints().addAll((float) x, (float) y, (float) zCurve);
                mesh.getTexCoords().addAll(ut, vt);
            }
        }
        int stride = uSegs + 1;
        for (int iv = 0; iv < vSegs; iv++) {
            for (int iu = 0; iu < uSegs; iu++) {
                int p0 = iv * stride + iu;
                int p1 = p0 + 1;
                int p2 = p0 + stride;
                int p3 = p2 + 1;
                mesh.getFaces().addAll(p0, p0, p1, p1, p2, p2);
                mesh.getFaces().addAll(p1, p1, p3, p3, p2, p2);
            }
        }
        return mesh;
    }

    /**
     * South Media Center — sculpted elliptical anime glass-and-concrete broadcast pavilion
     * replacing all 10 stacked boxes with curved crescent piers, outward-bowed curtain wall,
     * and an airfoil wingtip canopy roof.
     */
    private static Group buildMediaCenterSouth() {
        Group g = new Group();
        PhongMaterial shellMat = new PhongMaterial();
        shellMat.setDiffuseMap(createConcreteGrainTexture(128, ThemeTokens.ARCH_SHELL));
        PhongMaterial darkTrim = new PhongMaterial(ThemeTokens.ARCH_TRIM);
        PhongMaterial glassMat = new PhongMaterial(Color.rgb(26, 42, 58, 0.88));
        glassMat.setSpecularColor(Color.rgb(174, 206, 232));
        PhongMaterial accentWood = new PhongMaterial(Color.rgb(138, 78, 52));

        // 1) Twin curved elliptical end-piers embracing the glass lounge
        for (double side : new double[]{-1.0, 1.0}) {
            MeshView wingPier = new MeshView(createEllipticalPierMesh(side * 22.0, 82.5, side > 0));
            wingPier.setMaterial(shellMat);
            wingPier.setCullFace(CullFace.NONE);
            g.getChildren().add(wingPier);
        }

        // 2) Beveled matte South sightscreen at the ground apron
        MeshView sightWall = new MeshView(createBeveledScreenPanelMesh(18.0, 5.0, 0.65));
        sightWall.setTranslateY(2.6);
        sightWall.setTranslateZ(76.0);
        sightWall.setMaterial(darkTrim);
        g.getChildren().add(sightWall);

        // 3) Bowed panoramic broadcast glazing & sleek mid-floor curved spandrels
        MeshView lowerSpandrel = new MeshView(createParabolicWallMesh(-21.5, 21.5, 79.2, 77.2, 5.2, 6.2, 20));
        lowerSpandrel.setMaterial(shellMat);
        lowerSpandrel.setCullFace(CullFace.NONE);

        MeshView curvedGlass = new MeshView(createParabolicWallMesh(-21.0, 21.0, 79.6, 77.6, 6.2, 15.8, 22));
        curvedGlass.setMaterial(glassMat);
        curvedGlass.setCullFace(CullFace.NONE);

        MeshView midBelt = new MeshView(createParabolicWallMesh(-21.2, 21.2, 79.3, 77.3, 10.6, 11.3, 20));
        midBelt.setMaterial(accentWood);
        midBelt.setCullFace(CullFace.NONE);
        g.getChildren().addAll(lowerSpandrel, curvedGlass, midBelt);

        // Slim tubular curtain mullions across the bowed facade
        for (int i = -5; i <= 5; i++) {
            double mx = i * 3.8;
            double mz = 79.3 - 2.0 * Math.cos(Math.PI * 0.5 * (mx / 21.0));
            Cylinder mullion = new Cylinder(0.14, 9.6, 8);
            mullion.setTranslateX(mx);
            mullion.setTranslateY(11.0);
            mullion.setTranslateZ(mz);
            mullion.setMaterial(darkTrim);
            g.getChildren().add(mullion);
        }

        // 4) Sweeping airfoil elliptical roof deck + curved rear elevator cylinder
        MeshView wingRoof = new MeshView(createEllipticalWingRoofMesh(25.5, 9.5, 16.2, 18.0));
        wingRoof.setTranslateZ(83.5);
        wingRoof.setMaterial(shellMat);
        wingRoof.setCullFace(CullFace.NONE);

        Cylinder rearDrum = new Cylinder(5.5, 16.0, 18);
        rearDrum.setTranslateY(8.0);
        rearDrum.setTranslateZ(90.5);
        rearDrum.setMaterial(accentWood);

        g.getChildren().addAll(wingRoof, rearDrum);
        return g;
    }

    /**
     * Eastern Gallery & Club House tensile sails:
     * - Swept steel C-frame arches placed strictly OUTSIDE CLUB_HOUSE_UPPER (r = 86.2..94.2, zero seat clashes)
     * - Smooth 4-ring x 16-segment hyperbolic catenary tensile membranes at y >= 19.3m so back-row BLOCK_SELECT
     *   rays clear cleanly beneath the canopy inner lip.
     */
    private static Group buildEasternGalleryStructureAndTensileCanopies() {
        Group g = new Group();
        PhongMaterial steelRibMat = new PhongMaterial(Color.rgb(92, 100, 114));
        PhongMaterial tensileMat = new PhongMaterial(ThemeTokens.TENSILE_CANOPY);
        tensileMat.setSpecularColor(Color.rgb(255, 248, 232));

        int bays = 16;
        double degStart = -56.0;
        double degEnd = 58.0;
        for (int i = 0; i < bays; i++) {
            double deg = degStart + (degEnd - degStart) * ((i + 0.5) / bays);
            double rad = Math.toRadians(deg);

            // Swept rear pier standing behind CLUB_HOUSE_UPPER outer row (85.0 / 93.0)
            double pierX = 87.2 * Math.cos(rad);
            double pierZ = 95.2 * Math.sin(rad);
            Cylinder rearPier = new Cylinder(0.46, 19.6, 12);
            rearPier.setTranslateX(pierX);
            rearPier.setTranslateY(9.8);
            rearPier.setTranslateZ(pierZ);
            rearPier.setMaterial(steelRibMat);

            // Cantilevered forward boom curving from mast crown cleanly over the upper tier
            Cylinder boom = new Cylinder(0.24, 10.5, 10);
            boom.setTranslateX(85.2 * Math.cos(rad));
            boom.setTranslateY(21.2);
            boom.setTranslateZ(93.2 * Math.sin(rad));
            boom.getTransforms().addAll(
                    new Rotate(90.0 - deg, Rotate.Y_AXIS),
                    new Rotate(76.0, Rotate.X_AXIS)
            );
            boom.setMaterial(steelRibMat);

            Cylinder spire = new Cylinder(0.18, 6.2, 8);
            spire.setTranslateX(pierX);
            spire.setTranslateY(22.2);
            spire.setTranslateZ(pierZ);
            spire.setMaterial(steelRibMat);

            MeshView canopy = new MeshView(createConicalTensileBayMesh(7.6, 5.6, 4.0));
            canopy.setTranslateX(84.8 * Math.cos(rad));
            canopy.setTranslateY(19.3);
            canopy.setTranslateZ(92.8 * Math.sin(rad));
            canopy.setRotationAxis(Rotate.Y_AXIS);
            canopy.setRotate(90.0 - deg);
            canopy.setMaterial(tensileMat);
            canopy.setCullFace(CullFace.NONE);

            g.getChildren().addAll(rearPier, boom, spire, canopy);
        }
        return g;
    }

    public static MeshView createGreenGalleryHillockMesh() {
        StandGeometrySpec greenSpec = SylhetStadiumBlueprint.getSpec(StandCategory.GREEN_GALLERY);
        TriangleMesh mesh = new TriangleMesh();
        int rings = 10;
        int segments = 28;
        double degStart = greenSpec.getDegStart() - 2.5;
        double degEnd = greenSpec.getDegEnd() + 2.5;

        for (int r = 0; r < rings; r++) {
            double rt = (double) r / (rings - 1);
            double rx = (greenSpec.getRInnerX() - 1.5) + rt * 28.0;
            double rz = (greenSpec.getRInnerZ() - 1.5) + rt * 28.0;
            double y = (r <= 6) ? (greenSpec.treadY(r) - 0.12) : (greenSpec.treadY(6) + Math.sin((r - 6) * 0.45) * 2.8);
            for (int c = 0; c < segments; c++) {
                double ct = (double) c / (segments - 1);
                double rad = Math.toRadians(degStart + (degEnd - degStart) * ct);
                mesh.getPoints().addAll((float) (rx * Math.cos(rad)), (float) y, (float) (rz * Math.sin(rad)));
                mesh.getTexCoords().addAll((float) ct * 4f, (float) rt * 4f);
            }
        }
        for (int r = 0; r < rings - 1; r++) {
            for (int c = 0; c < segments - 1; c++) {
                int p0 = r * segments + c;
                int p1 = p0 + 1;
                int p2 = (r + 1) * segments + c;
                int p3 = p2 + 1;
                mesh.getFaces().addAll(p0, p0, p2, p2, p1, p1);
                mesh.getFaces().addAll(p1, p1, p2, p2, p3, p3);
            }
        }
        MeshView view = new MeshView(mesh);
        PhongMaterial hillMat = new PhongMaterial(ThemeTokens.GREEN_GALLERY_TURF);
        hillMat.setDiffuseMap(createTeaHillContourTexture(128));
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

        // Smooth continuous curved planter retaining wall instead of 8 rectangular boxes
        PhongMaterial brickCurb = new PhongMaterial(Color.rgb(96, 62, 46));
        MeshView curbWall = new MeshView(createCurvedRibbonMesh(-168.0, -122.0, 66.5, 73.5, 0.0, 1.35, 30, false));
        curbWall.setMaterial(brickCurb);
        curbWall.setCullFace(CullFace.NONE);
        MeshView curbTop = new MeshView(createHorizontalRingMesh(-168.0, -122.0, 66.2, 67.6, 73.2, 74.6, 1.35, 30));
        curbTop.setMaterial(new PhongMaterial(ThemeTokens.ARCH_SHELL));
        curbTop.setCullFace(CullFace.NONE);

        g.getChildren().addAll(curbWall, curbTop);
        return g;
    }

    /** Soft anime-style rounded tree bouquets along the Lakatura tea hillside and hillock ridge. */
    private static Group buildLakaturaFoliageClusters() {
        Group foliage = new Group();
        PhongMaterial leafDark = new PhongMaterial(Color.rgb(24, 62, 34));
        PhongMaterial leafMid = new PhongMaterial(Color.rgb(38, 92, 46));
        PhongMaterial leafSunlit = new PhongMaterial(Color.rgb(64, 118, 56));
        PhongMaterial trunkMat = new PhongMaterial(Color.rgb(66, 48, 36));

        double[][] ridgeTrees = {
                {-106, 13.8, -56, 5.2}, {-112, 14.5, -42, 6.0}, {-102, 13.6, -70, 5.4},
                {-96, 13.8, -88, 5.8}, {-118, 12.2, -24, 6.5}, {-124, 9.8, 18, 5.8},
                {116, 4.5, -52, 5.5}, {122, 5.2, 22, 6.0}, {-110, 6.2, 74, 5.5}
        };
        for (int i = 0; i < ridgeTrees.length; i++) {
            double tx = ridgeTrees[i][0], ty = ridgeTrees[i][1], tz = ridgeTrees[i][2], r = ridgeTrees[i][3];
            Cylinder trunk = new Cylinder(0.42, 4.2, 8);
            trunk.setTranslateX(tx);
            trunk.setTranslateY(ty + 1.8);
            trunk.setTranslateZ(tz);
            trunk.setMaterial(trunkMat);

            Sphere crownBase = new Sphere(r, 12);
            crownBase.setScaleY(0.72);
            crownBase.setTranslateX(tx);
            crownBase.setTranslateY(ty + 4.8);
            crownBase.setTranslateZ(tz);
            crownBase.setMaterial(i % 2 == 0 ? leafDark : leafMid);

            Sphere crownTop = new Sphere(r * 0.72, 10);
            crownTop.setScaleY(0.76);
            crownTop.setTranslateX(tx + r * 0.25);
            crownTop.setTranslateY(ty + 6.4);
            crownTop.setTranslateZ(tz - r * 0.20);
            crownTop.setMaterial(leafSunlit);

            foliage.getChildren().addAll(trunk, crownBase, crownTop);
        }
        return foliage;
    }

    private static Group buildWesternGalleryAndGiantScreen() {
        Group g = new Group();
        PhongMaterial screenFrame = new PhongMaterial(ThemeTokens.ARCH_TRIM);
        PhongMaterial steel = new PhongMaterial(Color.rgb(92, 100, 114));

        // Positioned smoothly behind WESTERN_GALLERY outer row (r=86.8/94.2 vs seat 78/85.5)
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

        // Smooth curved panoramic stadium scoreboard housing + glowing face
        MeshView rearShell = new MeshView(createCurvedRibbonMesh(degMin, degMax, 87.2, 94.6, 8.8, 16.8, 12, false));
        rearShell.setMaterial(screenFrame);
        rearShell.setCullFace(CullFace.NONE);

        MeshView topHood = new MeshView(createHorizontalRingMesh(degMin, degMax, 85.8, 87.6, 93.2, 95.0, 16.8, 12));
        topHood.setMaterial(screenFrame);
        topHood.setCullFace(CullFace.NONE);

        PhongMaterial ledMat = new PhongMaterial();
        Image screenImg = createGiantScreenTexture(640, 220, "BPL T20 · Sylhet Strikers vs Rangpur Riders");
        ledMat.setDiffuseMap(screenImg);
        ledMat.setSelfIlluminationMap(screenImg);

        MeshView screenFace = new MeshView(createCurvedRibbonMesh(degMin + 0.5, degMax - 0.5, 86.2, 93.6, 9.2, 16.4, 12, true));
        // Remap u texCoords cleanly from 0..1 without tiling so giant screen displays once
        if (screenFace.getMesh() instanceof TriangleMesh tm) {
            for (int i = 0; i < tm.getTexCoords().size(); i += 2) {
                tm.getTexCoords().set(i, tm.getTexCoords().get(i) / 4.0f);
            }
        }
        screenFace.setMaterial(ledMat);
        screenFace.setCullFace(CullFace.NONE);

        g.getChildren().addAll(rearShell, topHood, screenFace);
        return g;
    }

    private static Group buildScrollingLedRibbons(List<MeshView> scrollingRibbonsOut) {
        Group g = new Group();
        Image bannerImg = createLedBannerTexture(
                2048, 96,
                "SYLHET INTERNATIONAL CRICKET STADIUM   ·   GRAND STAND ৳2,000   ·   CLUB HOUSE ৳500–৳600   ·   SHAHEED ABU SAYED ৳250   ·   GREEN GALLERY ৳200");
        PhongMaterial ribbonMat = new PhongMaterial();
        ribbonMat.setDiffuseMap(bannerImg);
        ribbonMat.setSelfIlluminationMap(bannerImg);

        MeshView perimeterRibbon = new MeshView(createCurvedRibbonMesh(0, 360, 63.2, 71.2, 0.05, 1.05, 72, true));
        perimeterRibbon.setMaterial(ribbonMat);
        perimeterRibbon.setCullFace(CullFace.NONE);

        MeshView upperFasciaRibbon = new MeshView(createCurvedRibbonMesh(-56, 59, 76.6, 84.6, 8.35, 9.45, 36, true));
        upperFasciaRibbon.setMaterial(ribbonMat);
        upperFasciaRibbon.setCullFace(CullFace.NONE);

        MeshView northWestRibbon = new MeshView(createLinearRibbonMesh(-45, -13, -84.4, 7.55, 8.60));
        northWestRibbon.setMaterial(ribbonMat);
        northWestRibbon.setCullFace(CullFace.NONE);

        MeshView northEastRibbon = new MeshView(createLinearRibbonMesh(13, 45, -84.4, 7.55, 8.60));
        northEastRibbon.setMaterial(ribbonMat);
        northEastRibbon.setCullFace(CullFace.NONE);

        scrollingRibbonsOut.add(perimeterRibbon);
        scrollingRibbonsOut.add(upperFasciaRibbon);
        scrollingRibbonsOut.add(northWestRibbon);
        scrollingRibbonsOut.add(northEastRibbon);

        g.getChildren().addAll(perimeterRibbon, upperFasciaRibbon, northWestRibbon, northEastRibbon);
        return g;
    }

    public static Group buildFloodlightTowers() {
        Group towers = new Group();
        PhongMaterial mastMat = new PhongMaterial(Color.rgb(122, 130, 144));
        PhongMaterial collarMat = new PhongMaterial(Color.rgb(66, 74, 86));
        PhongMaterial headShellMat = new PhongMaterial(Color.rgb(42, 48, 58));
        PhongMaterial bulbMat = new PhongMaterial(Color.rgb(255, 248, 224));
        bulbMat.setSelfIlluminationMap(createLedBannerTexture(64, 64, " "));

        Image haloImg = createFloodlightHaloTexture(128);
        PhongMaterial haloMat = new PhongMaterial();
        haloMat.setDiffuseMap(haloImg);
        haloMat.setSelfIlluminationMap(haloImg);

        for (double[] spec : SylhetStadiumBlueprint.FLOODLIGHT_TOWERS) {
            Group tower = new Group();
            double x = spec[0], yBase = spec[1], z = spec[2], height = spec[3];

            // Tapered 3-tier architectural cylindrical pylon + structural ring collars (no boxy cages)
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

            // Curved rounded luminaire head cluster with halogen emitter discs + soft anime halo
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

            MeshView glowDisc = new MeshView(createVerticalQuadMesh(16.0, 12.0));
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

    /** True smooth 4-ring x 16-segment hyperbolic catenary tensile canopy bay. */
    public static TriangleMesh createConicalTensileBayMesh(double halfWidth, double halfDepth, double peakHeight) {
        TriangleMesh mesh = new TriangleMesh();
        int rings = 4;
        int segs = 16;
        mesh.getTexCoords().addAll(0.5f, 0.5f);
        mesh.getPoints().addAll(0f, (float) peakHeight, 0f);

        for (int r = 1; r <= rings; r++) {
            double rt = (double) r / rings;
            // Hyperbolic catenary sag curve + scalloped tension edge at outer rim
            double sag = peakHeight * Math.pow(1.0 - rt, 1.45);
            for (int s = 0; s < segs; s++) {
                double ang = 2.0 * Math.PI * s / segs;
                double scallop = (r == rings) ? -0.45 * Math.abs(Math.sin(2.0 * ang)) : 0.0;
                float px = (float) (halfWidth * rt * Math.cos(ang));
                float pz = (float) (halfDepth * rt * Math.sin(ang));
                float py = (float) (sag + scallop);
                mesh.getPoints().addAll(px, py, pz);
                mesh.getTexCoords().addAll((float) (0.5 + 0.5 * rt * Math.cos(ang)), (float) (0.5 + 0.5 * rt * Math.sin(ang)));
            }
        }

        // Peak fan
        for (int s = 0; s < segs; s++) {
            int p1 = 1 + s;
            int p2 = 1 + (s + 1) % segs;
            mesh.getFaces().addAll(0, 0, p1, p1, p2, p2);
        }
        // Catenary rings
        for (int r = 1; r < rings; r++) {
            int r0 = 1 + (r - 1) * segs;
            int r1 = 1 + r * segs;
            for (int s = 0; s < segs; s++) {
                int ns = (s + 1) % segs;
                int a = r0 + s, b = r0 + ns, c = r1 + ns, d = r1 + s;
                mesh.getFaces().addAll(a, a, d, d, c, c);
                mesh.getFaces().addAll(a, a, c, c, b, b);
            }
        }
        return mesh;
    }

    // ---- Smooth Procedural Curve Geometry Helpers ----

    private static TriangleMesh createParabolicWallMesh(
            double x0, double x1, double zEnds, double zCenter, double yBot, double yTop, int segs) {
        TriangleMesh mesh = new TriangleMesh();
        for (int i = 0; i <= segs; i++) {
            float t = (float) i / segs;
            double x = x0 + (x1 - x0) * t;
            double z = zEnds + (zCenter - zEnds) * Math.sin(Math.PI * t);
            mesh.getPoints().addAll((float) x, (float) yTop, (float) z);
            mesh.getPoints().addAll((float) x, (float) yBot, (float) z);
            mesh.getTexCoords().addAll(t, 0f, t, 1f);
        }
        for (int i = 0; i < segs; i++) {
            int p0 = i * 2, p1 = p0 + 1, p2 = p0 + 2, p3 = p0 + 3;
            mesh.getFaces().addAll(p0, p0, p1, p1, p2, p2);
            mesh.getFaces().addAll(p2, p2, p1, p1, p3, p3);
        }
        return mesh;
    }

    private static TriangleMesh createEllipticalWingRoofMesh(double halfW, double halfD, double yEdge, double yCrown) {
        TriangleMesh mesh = new TriangleMesh();
        int rings = 4;
        int segs = 28;
        mesh.getTexCoords().addAll(0.5f, 0.5f);
        mesh.getPoints().addAll(0f, (float) yCrown, 0f);
        for (int r = 1; r <= rings; r++) {
            double rt = (double) r / rings;
            double y = yCrown - (yCrown - yEdge) * rt * rt;
            for (int s = 0; s < segs; s++) {
                double a = 2.0 * Math.PI * s / segs;
                float x = (float) (halfW * rt * Math.cos(a));
                float z = (float) (halfD * rt * Math.sin(a) * (1.0 - 0.12 * Math.abs(Math.cos(a))));
                mesh.getPoints().addAll(x, (float) y, z);
                mesh.getTexCoords().addAll((float) (0.5 + 0.5 * rt * Math.cos(a)), (float) (0.5 + 0.5 * rt * Math.sin(a)));
            }
        }
        for (int s = 0; s < segs; s++) {
            int p1 = 1 + s, p2 = 1 + (s + 1) % segs;
            mesh.getFaces().addAll(0, 0, p1, p1, p2, p2);
        }
        for (int r = 1; r < rings; r++) {
            int r0 = 1 + (r - 1) * segs, r1 = 1 + r * segs;
            for (int s = 0; s < segs; s++) {
                int ns = (s + 1) % segs;
                int a = r0 + s, b = r0 + ns, c = r1 + ns, d = r1 + s;
                mesh.getFaces().addAll(a, a, d, d, c, c);
                mesh.getFaces().addAll(a, a, c, c, b, b);
            }
        }
        return mesh;
    }

    private static TriangleMesh createEllipticalPierMesh(double xCenter, double zCenter, boolean mirror) {
        TriangleMesh mesh = new TriangleMesh();
        List<Float> pts = new ArrayList<>();
        List<Integer> faces = new ArrayList<>();
        mesh.getTexCoords().addAll(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f);
        int segs = 12;
        double sign = mirror ? 1.0 : -1.0;
        for (int i = 0; i < segs; i++) {
            double t0 = (double) i / segs;
            double t1 = (double) (i + 1) / segs;
            double y0 = t0 * 16.8;
            double y1 = t1 * 16.8;
            double ox0 = xCenter + sign * (1.5 - 1.2 * Math.sin(Math.PI * t0));
            double ox1 = xCenter + sign * (1.5 - 1.2 * Math.sin(Math.PI * t1));
            double zFront0 = zCenter - 6.2 - 1.8 * Math.sin(Math.PI * t0);
            double zFront1 = zCenter - 6.2 - 1.8 * Math.sin(Math.PI * t1);
            double zBack0 = zCenter + 6.5;
            double zBack1 = zCenter + 6.5;
            addQuadToMesh(pts, faces,
                    (float) ox0, (float) y0, (float) zFront0,
                    (float) ox1, (float) y1, (float) zFront1,
                    (float) ox1, (float) y1, (float) zBack1,
                    (float) ox0, (float) y0, (float) zBack0);
        }
        for (float f : pts) mesh.getPoints().addAll(f);
        for (int f : faces) mesh.getFaces().addAll(f);
        return mesh;
    }

    private static TriangleMesh createBeveledScreenPanelMesh(double width, double height, double depth) {
        TriangleMesh mesh = new TriangleMesh();
        List<Float> pts = new ArrayList<>();
        List<Integer> faces = new ArrayList<>();
        mesh.getTexCoords().addAll(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f);
        float hw = (float) (width * 0.5);
        float hh = (float) (height * 0.5);
        float hd = (float) (depth * 0.5);
        float b = 0.45f;
        // Smooth chamfered octagon slab
        float[] px = {-hw + b, hw - b, hw, hw, hw - b, -hw + b, -hw, -hw};
        float[] py = {hh, hh, hh - b, -hh + b, -hh, -hh, -hh + b, hh - b};
        for (int i = 0; i < 8; i++) {
            int j = (i + 1) % 8;
            addQuadToMesh(pts, faces, px[i], py[i], hd, px[j], py[j], hd, px[j], py[j], -hd, px[i], py[i], -hd);
            addQuadToMesh(pts, faces, 0f, 0f, hd, px[i], py[i], hd, px[j], py[j], hd, px[j], py[j], hd);
            addQuadToMesh(pts, faces, 0f, 0f, -hd, px[j], py[j], -hd, px[i], py[i], -hd, px[i], py[i], -hd);
        }
        for (float f : pts) mesh.getPoints().addAll(f);
        for (int f : faces) mesh.getFaces().addAll(f);
        return mesh;
    }

    private static void appendLoftedTubeRing(
            List<Float> pts, List<Integer> faces,
            float bx, float by, float bz, float rBot,
            float tx, float ty, float tz, float rTop, int segs) {
        for (int i = 0; i < segs; i++) {
            double a0 = 2.0 * Math.PI * i / segs;
            double a1 = 2.0 * Math.PI * (i + 1) / segs;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            addQuadToMesh(pts, faces,
                    bx + rBot * c0, by, bz + rBot * s0,
                    bx + rBot * c1, by, bz + rBot * s1,
                    tx + rTop * c1, ty, tz + rTop * s1,
                    tx + rTop * c0, ty, tz + rTop * s0);
        }
    }

    private static void appendRoundedLoftSlab(
            List<Float> pts, List<Integer> faces,
            float[] zSlices, float[] xRadii, float[] yTops, float[] yBots, int xSegs) {
        for (int iz = 0; iz < zSlices.length - 1; iz++) {
            for (int ix = 0; ix < xSegs; ix++) {
                float u0 = -1f + 2f * ix / xSegs;
                float u1 = -1f + 2f * (ix + 1) / xSegs;
                float x00 = u0 * xRadii[iz], x10 = u1 * xRadii[iz];
                float x01 = u0 * xRadii[iz + 1], x11 = u1 * xRadii[iz + 1];
                float edgeDrop0 = 0.015f * u0 * u0;
                float edgeDrop1 = 0.015f * u1 * u1;
                addQuadToMesh(pts, faces,
                        x00, yTops[iz] - edgeDrop0, zSlices[iz],
                        x10, yTops[iz] - edgeDrop1, zSlices[iz],
                        x11, yTops[iz + 1] - edgeDrop1, zSlices[iz + 1],
                        x01, yTops[iz + 1] - edgeDrop0, zSlices[iz + 1]);
                addQuadToMesh(pts, faces,
                        x01, yBots[iz + 1], zSlices[iz + 1],
                        x11, yBots[iz + 1], zSlices[iz + 1],
                        x10, yBots[iz], zSlices[iz],
                        x00, yBots[iz], zSlices[iz]);
            }
            addQuadToMesh(pts, faces,
                    -xRadii[iz], yBots[iz], zSlices[iz],
                    -xRadii[iz], yTops[iz] - 0.015f, zSlices[iz],
                    -xRadii[iz + 1], yTops[iz + 1] - 0.015f, zSlices[iz + 1],
                    -xRadii[iz + 1], yBots[iz + 1], zSlices[iz + 1]);
            addQuadToMesh(pts, faces,
                    xRadii[iz + 1], yBots[iz + 1], zSlices[iz + 1],
                    xRadii[iz + 1], yTops[iz + 1] - 0.015f, zSlices[iz + 1],
                    xRadii[iz], yTops[iz] - 0.015f, zSlices[iz],
                    xRadii[iz], yBots[iz], zSlices[iz]);
        }
    }

    private static void appendCurvedShell(
            List<Float> pts, List<Integer> faces,
            int xSegs, int ySegs, float[] rowY, float[] rowW, float[] rowZ, float[] cupCurve, float thickness) {
        for (int iy = 0; iy < ySegs - 1; iy++) {
            for (int ix = 0; ix < xSegs; ix++) {
                float u0 = -1f + 2f * ix / xSegs;
                float u1 = -1f + 2f * (ix + 1) / xSegs;
                float x00 = u0 * rowW[iy], x10 = u1 * rowW[iy];
                float x01 = u0 * rowW[iy + 1], x11 = u1 * rowW[iy + 1];
                float z00 = rowZ[iy] + cupCurve[iy] * u0 * u0;
                float z10 = rowZ[iy] + cupCurve[iy] * u1 * u1;
                float z01 = rowZ[iy + 1] + cupCurve[iy + 1] * u0 * u0;
                float z11 = rowZ[iy + 1] + cupCurve[iy + 1] * u1 * u1;
                addQuadToMesh(pts, faces, x00, rowY[iy], z00, x10, rowY[iy], z10, x11, rowY[iy + 1], z11, x01, rowY[iy + 1], z01);
                addQuadToMesh(pts, faces,
                        x10, rowY[iy], z10 - thickness, x00, rowY[iy], z00 - thickness,
                        x01, rowY[iy + 1], z01 - thickness, x11, rowY[iy + 1], z11 - thickness);
            }
        }
    }

    private static void appendCurvedArmrest(List<Float> pts, List<Integer> faces, float xCenter) {
        float[][] path = {
                {xCenter, 0.24f, -0.15f},
                {xCenter, 0.22f, -0.02f},
                {xCenter, 0.19f, 0.13f},
                {xCenter, 0.03f, 0.17f}
        };
        for (int i = 0; i < path.length - 1; i++) {
            float[] p = path[i], q = path[i + 1];
            appendLoftedTubeRing(pts, faces, p[0], p[1], p[2], 0.026f, q[0], q[1], q[2], 0.024f, 6);
        }
    }

    private static TriangleMesh createHorizontalRingMesh(
            double degStart, double degEnd,
            double rxInner, double rxOuter, double rzInner, double rzOuter,
            double y, int segments) {
        TriangleMesh mesh = new TriangleMesh();
        for (int i = 0; i <= segments; i++) {
            double t = (double) i / segments;
            double rad = Math.toRadians(degStart + (degEnd - degStart) * t);
            mesh.getPoints().addAll((float) (rxInner * Math.cos(rad)), (float) y, (float) (rzInner * Math.sin(rad)));
            mesh.getPoints().addAll((float) (rxOuter * Math.cos(rad)), (float) y, (float) (rzOuter * Math.sin(rad)));
            mesh.getTexCoords().addAll((float) t, 0f, (float) t, 1f);
        }
        for (int i = 0; i < segments; i++) {
            int p0 = i * 2, p1 = p0 + 1, p2 = p0 + 2, p3 = p0 + 3;
            mesh.getFaces().addAll(p0, p0, p1, p1, p2, p2);
            mesh.getFaces().addAll(p2, p2, p1, p1, p3, p3);
        }
        return mesh;
    }

    private static TriangleMesh createCurvedRibbonMesh(
            double degStart, double degEnd, double rx, double rz,
            double yBot, double yTop, int segments, boolean flipUForInteriorReadability) {
        TriangleMesh mesh = new TriangleMesh();
        for (int i = 0; i <= segments; i++) {
            double t = (double) i / segments;
            double rad = Math.toRadians(degStart + (degEnd - degStart) * t);
            float x = (float) (rx * Math.cos(rad));
            float z = (float) (rz * Math.sin(rad));
            float u = (float) ((flipUForInteriorReadability ? (1.0 - t) : t) * 4.0);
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
        mesh.getTexCoords().addAll(0f, 0f, 0f, 1f, 2f, 0f, 2f, 1f);
        mesh.getFaces().addAll(0, 0, 1, 1, 2, 2, 2, 2, 1, 1, 3, 3);
        return mesh;
    }

    private static TriangleMesh createVerticalQuadMesh(double width, double height) {
        TriangleMesh mesh = new TriangleMesh();
        float hw = (float) (width * 0.5);
        float hh = (float) (height * 0.5);
        mesh.getPoints().addAll(-hw, hh, 0f, -hw, -hh, 0f, hw, hh, 0f, hw, -hh, 0f);
        mesh.getTexCoords().addAll(0f, 0f, 0f, 1f, 1f, 0f, 1f, 1f);
        mesh.getFaces().addAll(0, 0, 1, 1, 2, 2, 2, 2, 1, 1, 3, 3);
        return mesh;
    }

    private static double smoothstep(double edge0, double edge1, double x) {
        double t = Math.max(0.0, Math.min(1.0, (x - edge0) / (edge1 - edge0)));
        return t * t * (3.0 - 2.0 * t);
    }

    private static void addQuadToMesh(List<Float> pts, List<Integer> faces,
                                      float x0, float y0, float z0, float x1, float y1, float z1,
                                      float x2, float y2, float z2, float x3, float y3, float z3) {
        int base = pts.size() / 3;
        pts.add(x0); pts.add(y0); pts.add(z0);
        pts.add(x1); pts.add(y1); pts.add(z1);
        pts.add(x2); pts.add(y2); pts.add(z2);
        pts.add(x3); pts.add(y3); pts.add(z3);
        faces.add(base);     faces.add(0); faces.add(base + 1); faces.add(1); faces.add(base + 2); faces.add(2);
        faces.add(base);     faces.add(0); faces.add(base + 2); faces.add(2); faces.add(base + 3); faces.add(3);
    }
}
