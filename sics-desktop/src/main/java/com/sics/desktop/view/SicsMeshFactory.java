package com.sics.desktop.view;

import com.sics.core.model.Seat;
import com.sics.core.model.SeatStatus;
import com.sics.core.model.StandCategory;
import com.sics.core.stadium.StandGeometrySpec;
import com.sics.core.stadium.SylhetStadiumBlueprint;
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
import javafx.scene.shape.TriangleMesh;
import javafx.scene.transform.Rotate;

import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Architectural SICS 3D geometry & texture factory engineered for both
 * real-life visual fidelity (from Context BD photos/sections) and low-GPU efficiency
 * via material-batched TriangleMeshes.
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
     * Merges all ~1,894 stadium seats into at most 6 material-batched MeshViews so weak GPUs
     * render the entire stadium in a handful of draw calls instead of ~2,000 separate nodes.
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
                    pw.setColor(x, y, Color.rgb(206, 214, 204));
                } else if (ir2 > 0.966 && ir2 < 1.022) {
                    pw.setColor(x, y, Color.rgb(176, 190, 174));
                } else if (r2 <= 1.0) {
                    double radialShade = (1.0 - 0.15 * Math.min(1.0, r2)) * grain;
                    pw.setColor(x, y, turf.deriveColor(0, 1.0, radialShade, 1.0));
                } else {
                    // Realistic dark warning track / drain apron outside boundary rope
                    pw.setColor(x, y, Color.rgb(34, 39, 42).deriveColor(0, 1.0, grain, 1.0));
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
                double mod = (seam || vSeam) ? 0.87 : (0.95 + (hash / 255.0) * 0.09);
                pw.setColor(x, y, baseColor.deriveColor(0, 1.0, mod, 1.0));
            }
        }
        return img;
    }

    public static Image createLedBannerTexture(int width, int height, String message) {
        BufferedImage buf = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = buf.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        // Sleek understated matte-black LED fascia matching the reference video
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
                width, height, new java.awt.Color(20, 25, 36));
        g.setPaint(gp);
        g.fillRect(0, 0, width, height);

        g.setColor(new java.awt.Color(218, 168, 52));
        g.drawRect(6, 6, width - 12, height - 12);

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

    public static TriangleMesh createSculptedSeatMesh() {
        TriangleMesh mesh = new TriangleMesh();
        List<Float> pts = new ArrayList<>();
        List<Integer> faces = new ArrayList<>();
        mesh.getTexCoords().addAll(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f);

        // Sleek tapered pedestal
        appendTaperedPrism(pts, faces, 0f, -0.42f, -0.04f, 0.14f, 0.16f, 0f, -0.08f, 0.00f, 0.20f, 0.22f);
        // Contoured waterfall seat cushion
        appendTaperedPrism(pts, faces, 0f, -0.08f, 0.03f, 0.50f, 0.42f, 0f, 0.03f, 0.04f, 0.54f, 0.46f);
        appendTaperedPrism(pts, faces, 0f, -0.05f, 0.25f, 0.46f, 0.07f, 0f, 0.01f, 0.24f, 0.50f, 0.07f);

        // Curved ergonomic shell backrest
        float[][] backProfile = {
                {-0.26f, -0.17f, -0.09f, -0.21f},
                {-0.09f, -0.21f,  0.09f, -0.21f},
                { 0.09f, -0.21f,  0.26f, -0.17f}
        };
        for (int i = 0; i < backProfile.length; i++) {
            float x0 = backProfile[i][0], z0 = backProfile[i][1];
            float x1 = backProfile[i][2], z1 = backProfile[i][3];
            float topShrink = (i == 0) ? 0.04f : (i == 2 ? -0.04f : 0f);
            appendAngledPanel(pts, faces,
                    x0, 0.02f, z0, x1, 0.02f, z1,
                    x0 + (i == 0 ? topShrink : 0f), 0.55f, z0 - 0.08f,
                    x1 + (i == 2 ? topShrink : 0f), 0.55f, z1 - 0.08f,
                    0.065f);
        }

        // Slim armrests
        appendTaperedPrism(pts, faces, -0.28f, 0.04f, 0.00f, 0.045f, 0.34f, -0.28f, 0.16f, 0.02f, 0.055f, 0.36f);
        appendTaperedPrism(pts, faces,  0.28f, 0.04f, 0.00f, 0.045f, 0.34f,  0.28f, 0.16f, 0.02f, 0.055f, 0.36f);

        for (float f : pts) mesh.getPoints().addAll(f);
        for (int f : faces) mesh.getFaces().addAll(f);
        return mesh;
    }

    public static TriangleMesh createGreenGalleryMatMesh() {
        TriangleMesh mesh = new TriangleMesh();
        List<Float> pts = new ArrayList<>();
        List<Integer> faces = new ArrayList<>();
        mesh.getTexCoords().addAll(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f);
        appendTaperedPrism(pts, faces, 0f, -0.42f, 0f, 0.86f, 0.66f, 0f, -0.26f, 0f, 0.74f, 0.56f);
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

        // Single continuous sculpted 500x500m terrain with smooth Lakatura tea hills (zero blocky boxes!)
        MeshView terrain = new MeshView(createContinuousLakaturaTerrainMesh());
        terrain.setMaterial(new PhongMaterial(ThemeTokens.TERRAIN_BASE));
        terrain.setCullFace(CullFace.NONE);
        g.getChildren().add(terrain);

        // Outfield disc
        Cylinder outfield = new Cylinder(1.0, 0.14, 72);
        outfield.setScaleX(SylhetStadiumBlueprint.FIELD_RADIUS_X + 4.5);
        outfield.setScaleZ(SylhetStadiumBlueprint.FIELD_RADIUS_Z + 4.5);
        outfield.setTranslateY(0.02);
        PhongMaterial turfMat = new PhongMaterial();
        turfMat.setDiffuseMap(createStripedOutfieldTexture(1024, 1024));
        outfield.setMaterial(turfMat);
        g.getChildren().add(outfield);

        // Subtle pitch square + 5 clay pitches (natural tones, zero neon)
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

        PhongMaterial whiteMat = new PhongMaterial(Color.rgb(212, 216, 210));
        PhongMaterial stumpMat = new PhongMaterial(Color.rgb(200, 174, 114));
        for (int endSign : new int[]{-1, 1}) {
            Box crease = new Box(3.66, 0.07, 0.12);
            crease.setTranslateY(0.13);
            crease.setTranslateZ(endSign * 8.8);
            crease.setMaterial(whiteMat);
            g.getChildren().add(crease);

            for (int s = -1; s <= 1; s++) {
                Cylinder stump = new Cylinder(0.045, 0.74, 6);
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
        int grid = 34;
        float span = 250f;
        for (int gz = 0; gz < grid; gz++) {
            float tz = (float) gz / (grid - 1);
            float z = -span + tz * 2f * span;
            for (int gx = 0; gx < grid; gx++) {
                float tx = (float) gx / (grid - 1);
                float x = -span + tx * 2f * span;
                double ell = Math.hypot(x / 98.0, z / 106.0);
                double y = -0.15;
                if (ell > 1.04) {
                    double blend = Math.min(1.0, (ell - 1.04) * 1.4);
                    // Gentle rolling tea-garden hills, stronger on West (-X)
                    double hill = 7.0 * Math.sin(x * 0.025) * Math.cos(z * 0.022)
                            + 6.5 * Math.cos((x + z) * 0.018);
                    double westBias = x < -70 ? Math.min(14.0, (-x - 70) * 0.16) : 0.0;
                    double edgeFade = Math.max(0.0, 1.0 - Math.max(Math.abs(x), Math.abs(z)) / span);
                    y = -0.15 + blend * Math.max(0.0, hill + westBias) * edgeFade;
                }
                mesh.getPoints().addAll(x, (float) y, z);
                mesh.getTexCoords().addAll(tx, tz);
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
        shellMat.setDiffuseMap(createConcreteGrainTexture(128, Color.rgb(32, 36, 44)));
        PhongMaterial ribMat = new PhongMaterial(Color.rgb(52, 58, 68));

        MeshView eastOuterWall = new MeshView(createCurvedRibbonMesh(-60, 62, 91.5, 99.5, 0.0, 9.8, 36, false));
        eastOuterWall.setMaterial(shellMat);
        eastOuterWall.setCullFace(CullFace.NONE);

        MeshView swOuterWall = new MeshView(createCurvedRibbonMesh(116, 173, 83.5, 91.0, 0.0, 6.8, 20, false));
        swOuterWall.setMaterial(shellMat);
        swOuterWall.setCullFace(CullFace.NONE);

        MeshView eastDeck = new MeshView(createHorizontalRingMesh(-60, 62, 85.0, 91.8, 93.0, 99.8, 0.25, 36));
        eastDeck.setMaterial(ribMat);
        eastDeck.setCullFace(CullFace.NONE);

        g.getChildren().addAll(eastOuterWall, swOuterWall, eastDeck);
        return g;
    }

    private static Group buildAllSteppedRiserStands() {
        Group g = new Group();
        PhongMaterial concreteRiserMat = new PhongMaterial();
        concreteRiserMat.setDiffuseMap(createConcreteGrainTexture(128, ThemeTokens.CONCRETE_RISER));

        PhongMaterial upperDeckMat = new PhongMaterial();
        upperDeckMat.setDiffuseMap(createConcreteGrainTexture(128, ThemeTokens.CONCRETE_UPPER));

        PhongMaterial grassStepMat = new PhongMaterial(ThemeTokens.GREEN_GALLERY_TURF);
        PhongMaterial railMat = new PhongMaterial(Color.rgb(122, 130, 144));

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

            if (!spec.isLinearNorthWing() && spec.getYBase() > 6.0) {
                MeshView rail = new MeshView(createCurvedRibbonMesh(
                        spec.getDegStart(), spec.getDegEnd(),
                        spec.getRInnerX() - 0.7, spec.getRInnerZ() - 0.7,
                        spec.getYBase() + 0.1, spec.getYBase() + 0.70, 24, false));
                rail.setMaterial(railMat);
                rail.setCullFace(CullFace.NONE);
                g.getChildren().add(rail);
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
        int segs = spec.isLinearNorthWing() ? 10 : 26;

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
                    double rad0 = Math.toRadians(spec.getDegStart() - 0.8 + (spec.getDegEnd() - spec.getDegStart() + 1.6) * t0);
                    double rad1 = Math.toRadians(spec.getDegStart() - 0.8 + (spec.getDegEnd() - spec.getDegStart() + 1.6) * t1);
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

    private static Group buildGrandStandNorth() {
        Group g = new Group();
        PhongMaterial concrete = new PhongMaterial();
        concrete.setDiffuseMap(createConcreteGrainTexture(128, ThemeTokens.ARCH_SHELL));
        PhongMaterial darkTrim = new PhongMaterial(ThemeTokens.ARCH_TRIM);
        PhongMaterial vipGlass = new PhongMaterial(Color.rgb(34, 48, 62));
        vipGlass.setSpecularColor(Color.rgb(140, 170, 195));
        PhongMaterial redRoofMat = new PhongMaterial(ThemeTokens.GRAND_STAND_ROOF);

        Box spine = new Box(98.0, 14.2, 8.0);
        spine.setTranslateY(7.1);
        spine.setTranslateZ(-96.5);
        spine.setMaterial(concrete);
        g.getChildren().add(spine);

        Box sightscreen = new Box(22.0, 6.4, 1.2);
        sightscreen.setTranslateY(3.2);
        sightscreen.setTranslateZ(-75.2);
        sightscreen.setMaterial(darkTrim);
        g.getChildren().add(sightscreen);

        // Recessed tinted architectural VIP glass (no loud neon signboard)
        Box vipPanel = new Box(88.0, 3.0, 0.8);
        vipPanel.setTranslateY(12.8);
        vipPanel.setTranslateZ(-92.3);
        vipPanel.setMaterial(vipGlass);
        g.getChildren().add(vipPanel);

        // Dark architectural mullions + eave trim
        for (int i = -10; i <= 10; i++) {
            Box mullion = new Box(0.32, 5.2, 0.45);
            mullion.setTranslateX(i * 4.2);
            mullion.setTranslateY(12.2);
            mullion.setTranslateZ(-92.0);
            mullion.setMaterial(darkTrim);
            g.getChildren().add(mullion);
        }

        Box eaveTrim = new Box(99.0, 0.45, 15.0);
        eaveTrim.setTranslateY(14.55);
        eaveTrim.setTranslateZ(-93.2);
        eaveTrim.setMaterial(darkTrim);
        g.getChildren().add(eaveTrim);

        for (int side : new int[]{-1, 1}) {
            for (int c = 0; c < 4; c++) {
                Cylinder col = new Cylinder(0.46, 8.6, 10);
                col.setTranslateX(side * (16.0 + c * 9.0));
                col.setTranslateY(4.3);
                col.setTranslateZ(-85.0);
                col.setMaterial(darkTrim);
                g.getChildren().add(col);
            }
        }

        // Low-pitched architectural 11-gable terracotta roof matching photo 13.jpg
        for (int i = -5; i <= 5; i++) {
            boolean center = (i == 0);
            double w = center ? 11.8 : 8.4;
            double h = center ? 3.2 : 2.2;
            MeshView gable = new MeshView(createGablePrismMesh(w, h, 14.5));
            gable.setMaterial(redRoofMat);
            gable.setCullFace(CullFace.NONE);
            gable.setTranslateX(i * 8.6);
            gable.setTranslateY(14.75);
            gable.setTranslateZ(-93.2);
            g.getChildren().add(gable);
        }
        return g;
    }

    private static Group buildMediaCenterSouth() {
        Group g = new Group();
        PhongMaterial whiteFrame = new PhongMaterial();
        whiteFrame.setDiffuseMap(createConcreteGrainTexture(128, ThemeTokens.ARCH_SHELL));
        PhongMaterial darkSight = new PhongMaterial(ThemeTokens.ARCH_TRIM);
        PhongMaterial glassBodyMat = new PhongMaterial(Color.rgb(24, 34, 46));
        glassBodyMat.setSpecularColor(Color.rgb(130, 160, 185));
        PhongMaterial terracotta = new PhongMaterial(Color.rgb(112, 58, 42));

        Box leftWall = new Box(2.2, 17.0, 15.0);
        leftWall.setTranslateX(-23.0);
        leftWall.setTranslateY(8.5);
        leftWall.setTranslateZ(82.5);
        leftWall.setMaterial(whiteFrame);

        Box rightWall = new Box(2.2, 17.0, 15.0);
        rightWall.setTranslateX(23.0);
        rightWall.setTranslateY(8.5);
        rightWall.setTranslateZ(82.5);
        rightWall.setMaterial(whiteFrame);

        Box roofSlab = new Box(48.2, 1.6, 16.5);
        roofSlab.setTranslateY(16.9);
        roofSlab.setTranslateZ(82.0);
        roofSlab.setMaterial(whiteFrame);

        Box midSlab = new Box(44.8, 1.0, 13.5);
        midSlab.setTranslateY(5.8);
        midSlab.setTranslateZ(82.5);
        midSlab.setMaterial(whiteFrame);

        Box deckDivider = new Box(44.2, 0.45, 12.0);
        deckDivider.setTranslateY(9.2);
        deckDivider.setTranslateZ(82.5);
        deckDivider.setMaterial(whiteFrame);

        Box sightWall = new Box(20.0, 5.2, 1.2);
        sightWall.setTranslateY(2.6);
        sightWall.setTranslateZ(76.0);
        sightWall.setMaterial(darkSight);

        Box glassBody = new Box(43.0, 6.2, 10.6);
        glassBody.setTranslateY(9.6);
        glassBody.setTranslateZ(83.0);
        glassBody.setMaterial(glassBodyMat);

        Box rearCore = new Box(14.0, 15.5, 4.5);
        rearCore.setTranslateY(7.75);
        rearCore.setTranslateZ(91.5);
        rearCore.setMaterial(terracotta);

        g.getChildren().addAll(leftWall, rightWall, roofSlab, midSlab, deckDivider, sightWall, glassBody, rearCore);

        // Glass curtain-wall mullions + top camera deck ribs
        for (int i = -5; i <= 5; i++) {
            Box mullion = new Box(0.28, 6.2, 0.35);
            mullion.setTranslateX(i * 3.8);
            mullion.setTranslateY(9.6);
            mullion.setTranslateZ(77.6);
            mullion.setMaterial(darkSight);

            Box rib = new Box(0.45, 3.8, 1.0);
            rib.setTranslateX(i * 3.8);
            rib.setTranslateY(14.5);
            rib.setTranslateZ(76.2);
            rib.setMaterial(whiteFrame);
            g.getChildren().addAll(mullion, rib);
        }
        return g;
    }

    private static Group buildEasternGalleryStructureAndTensileCanopies() {
        Group g = new Group();
        PhongMaterial colMat = new PhongMaterial(ThemeTokens.CONCRETE_UPPER);
        PhongMaterial steelPole = new PhongMaterial(Color.rgb(92, 98, 110));
        PhongMaterial tensileMat = new PhongMaterial(ThemeTokens.TENSILE_CANOPY);

        int bays = 16;
        double degStart = -56.0;
        double degEnd = 58.0;
        for (int i = 0; i < bays; i++) {
            double deg = degStart + (degEnd - degStart) * ((i + 0.5) / bays);
            double rad = Math.toRadians(deg);

            Cylinder col = new Cylinder(0.52, 9.2, 10);
            col.setTranslateX(78.2 * Math.cos(rad));
            col.setTranslateY(4.6);
            col.setTranslateZ(86.2 * Math.sin(rad));
            col.setMaterial(colMat);

            Cylinder mast = new Cylinder(0.20, 9.5, 8);
            mast.setTranslateX(85.8 * Math.cos(rad));
            mast.setTranslateY(15.6);
            mast.setTranslateZ(93.8 * Math.sin(rad));
            mast.setMaterial(steelPole);

            MeshView canopy = new MeshView(createConicalTensileBayMesh(7.4, 6.6, 3.6));
            canopy.setTranslateX(82.5 * Math.cos(rad));
            canopy.setTranslateY(16.6);
            canopy.setTranslateZ(90.5 * Math.sin(rad));
            canopy.setRotationAxis(Rotate.Y_AXIS);
            canopy.setRotate(90.0 - deg);
            canopy.setMaterial(tensileMat);
            canopy.setCullFace(CullFace.NONE);

            g.getChildren().addAll(col, mast, canopy);
        }
        return g;
    }

    public static MeshView createGreenGalleryHillockMesh() {
        StandGeometrySpec greenSpec = SylhetStadiumBlueprint.getSpec(StandCategory.GREEN_GALLERY);
        TriangleMesh mesh = new TriangleMesh();
        int rings = 9;
        int segments = 22;
        double degStart = greenSpec.getDegStart() - 2.0;
        double degEnd = greenSpec.getDegEnd() + 2.0;

        for (int r = 0; r < rings; r++) {
            double rt = (double) r / (rings - 1);
            double rx = (greenSpec.getRInnerX() - 1.5) + rt * 26.0;
            double rz = (greenSpec.getRInnerZ() - 1.5) + rt * 26.0;
            double y = (r <= 6) ? (greenSpec.treadY(r) - 0.12) : (greenSpec.treadY(6) + (r - 6) * 1.1);
            for (int c = 0; c < segments; c++) {
                double ct = (double) c / (segments - 1);
                double rad = Math.toRadians(degStart + (degEnd - degStart) * ct);
                mesh.getPoints().addAll((float) (rx * Math.cos(rad)), (float) y, (float) (rz * Math.sin(rad)));
                mesh.getTexCoords().addAll((float) ct, (float) rt);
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
        view.setMaterial(new PhongMaterial(ThemeTokens.GREEN_GALLERY_TURF));
        view.setCullFace(CullFace.NONE);
        return view;
    }

    private static Group buildGreenGalleryAccents() {
        Group g = new Group();
        MeshView hillTent = new MeshView(createConicalTensileBayMesh(7.0, 7.0, 3.2));
        hillTent.setTranslateX(-79.0);
        hillTent.setTranslateY(15.2);
        hillTent.setTranslateZ(-58.0);
        hillTent.setMaterial(new PhongMaterial(ThemeTokens.TENSILE_CANOPY));
        hillTent.setCullFace(CullFace.NONE);
        g.getChildren().add(hillTent);

        PhongMaterial brick = new PhongMaterial(Color.rgb(92, 56, 40));
        for (int i = 0; i < 8; i++) {
            double deg = -165.0 + i * 5.8;
            double rad = Math.toRadians(deg);
            Box wall = new Box(7.5, 1.3, 0.8);
            wall.setTranslateX(66.5 * Math.cos(rad));
            wall.setTranslateY(0.65);
            wall.setTranslateZ(73.5 * Math.sin(rad));
            wall.setRotationAxis(Rotate.Y_AXIS);
            wall.setRotate(90.0 - deg);
            wall.setMaterial(brick);
            g.getChildren().add(wall);
        }
        return g;
    }

    private static Group buildWesternGalleryAndGiantScreen() {
        Group g = new Group();
        PhongMaterial screenFrame = new PhongMaterial(ThemeTokens.ARCH_TRIM);
        PhongMaterial steel = new PhongMaterial(Color.rgb(88, 96, 108));

        double screenDeg = 169.0;
        double sRad = Math.toRadians(screenDeg);
        double sx = 82.0 * Math.cos(sRad);
        double sz = 89.0 * Math.sin(sRad);
        double yawToCenter = Math.toDegrees(Math.atan2(-sx, -sz));

        for (int p : new int[]{-6, 6}) {
            Cylinder post = new Cylinder(0.36, 11.0, 8);
            post.setTranslateX(sx);
            post.setTranslateY(5.5);
            post.setTranslateZ(sz + p);
            post.setMaterial(steel);
            g.getChildren().add(post);
        }

        Box screenCabinet = new Box(21.0, 8.2, 1.2);
        screenCabinet.setTranslateX(sx);
        screenCabinet.setTranslateY(12.6);
        screenCabinet.setTranslateZ(sz);
        screenCabinet.setRotationAxis(Rotate.Y_AXIS);
        screenCabinet.setRotate(yawToCenter);
        screenCabinet.setMaterial(screenFrame);

        PhongMaterial ledMat = new PhongMaterial();
        Image screenImg = createGiantScreenTexture(640, 220, "BPL T20 · Sylhet Strikers vs Rangpur Riders");
        ledMat.setDiffuseMap(screenImg);
        ledMat.setSelfIlluminationMap(screenImg);

        double toCenterLen = Math.hypot(sx, sz);
        MeshView screenFace = new MeshView(createVerticalQuadMesh(19.6, 7.0));
        screenFace.setTranslateX(sx + (-sx / toCenterLen) * 0.68);
        screenFace.setTranslateY(12.6);
        screenFace.setTranslateZ(sz + (-sz / toCenterLen) * 0.68);
        screenFace.setRotationAxis(Rotate.Y_AXIS);
        screenFace.setRotate(yawToCenter);
        screenFace.setMaterial(ledMat);
        screenFace.setCullFace(CullFace.NONE);

        g.getChildren().addAll(screenCabinet, screenFace);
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
            int p0 = i * 2;
            int p1 = p0 + 1;
            int p2 = p0 + 2;
            int p3 = p0 + 3;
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
            int p0 = i * 2;
            int p1 = p0 + 1;
            int p2 = p0 + 2;
            int p3 = p0 + 3;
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

    public static Group buildFloodlightTowers() {
        Group towers = new Group();
        PhongMaterial trussMat = new PhongMaterial(Color.rgb(118, 126, 138));
        PhongMaterial headMat = new PhongMaterial(Color.rgb(245, 240, 224));
        headMat.setSelfIlluminationMap(createLedBannerTexture(64, 64, "·····"));

        for (double[] spec : SylhetStadiumBlueprint.FLOODLIGHT_TOWERS) {
            Group tower = new Group();
            double x = spec[0], yBase = spec[1], z = spec[2], height = spec[3];

            for (double ox : new double[]{-1.1, 1.1}) {
                for (double oz : new double[]{-1.1, 1.1}) {
                    Cylinder leg = new Cylinder(0.15, height, 6);
                    leg.setTranslateX(x + ox);
                    leg.setTranslateY(yBase + height * 0.5);
                    leg.setTranslateZ(z + oz);
                    leg.setMaterial(trussMat);
                    tower.getChildren().add(leg);
                }
            }
            for (int ring = 1; ring <= 6; ring++) {
                Box brace = new Box(2.4, 0.20, 2.4);
                brace.setTranslateX(x);
                brace.setTranslateY(yBase + (height / 6.5) * ring);
                brace.setTranslateZ(z);
                brace.setMaterial(trussMat);
                tower.getChildren().add(brace);
            }

            Box lampPanel = new Box(9.4, 5.6, 1.0);
            lampPanel.setTranslateX(x);
            lampPanel.setTranslateY(yBase + height + 1.4);
            lampPanel.setTranslateZ(z);
            double yawToCenter = Math.toDegrees(Math.atan2(-x, -z));
            lampPanel.getTransforms().addAll(
                    new Rotate(yawToCenter, Rotate.Y_AXIS),
                    new Rotate(-18.0, Rotate.X_AXIS)
            );
            lampPanel.setMaterial(headMat);

            tower.getChildren().add(lampPanel);
            towers.getChildren().add(tower);
        }
        return towers;
    }

    public static TriangleMesh createConicalTensileBayMesh(double halfWidth, double halfDepth, double peakHeight) {
        TriangleMesh mesh = new TriangleMesh();
        float w = (float) halfWidth;
        float d = (float) halfDepth;
        float h = (float) peakHeight;

        mesh.getPoints().addAll(
                0f, h, 0f,
                -w, 0.25f, -d,
                 0, -0.35f, -d * 0.92f,
                 w, 0.25f, -d,
                 w * 0.94f, -0.30f, 0f,
                 w, 0.25f,  d,
                 0, -0.35f,  d * 0.92f,
                -w, 0.25f,  d,
                -w * 0.94f, -0.30f, 0f
        );
        mesh.getTexCoords().addAll(0.5f, 0.5f, 0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f);
        for (int i = 1; i <= 8; i++) {
            int next = (i == 8) ? 1 : (i + 1);
            mesh.getFaces().addAll(0, 0, i, 1, next, 2);
        }
        return mesh;
    }

    private static TriangleMesh createGablePrismMesh(double width, double height, double depth) {
        TriangleMesh mesh = new TriangleMesh();
        float hw = (float) (width * 0.5);
        float hd = (float) (depth * 0.5);
        float h = (float) height;

        mesh.getPoints().addAll(
                -hw, 0f, -hd, hw, 0f, -hd, 0f, h, -hd,
                -hw, 0f, hd, hw, 0f, hd, 0f, h, hd
        );
        mesh.getTexCoords().addAll(0f, 0f, 1f, 0f, 0.5f, 1f);
        mesh.getFaces().addAll(
                0, 0, 1, 1, 2, 2,
                3, 0, 5, 2, 4, 1,
                0, 0, 2, 2, 5, 2, 0, 0, 5, 2, 3, 0,
                1, 1, 4, 1, 5, 2, 1, 1, 5, 2, 2, 2
        );
        return mesh;
    }

    private static void appendTaperedPrism(List<Float> pts, List<Integer> faces,
                                           float bx, float by, float bz, float bw, float bd,
                                           float tx, float ty, float tz, float tw, float td) {
        float x0b = bx - bw * 0.5f, x1b = bx + bw * 0.5f, z0b = bz - bd * 0.5f, z1b = bz + bd * 0.5f;
        float x0t = tx - tw * 0.5f, x1t = tx + tw * 0.5f, z0t = tz - td * 0.5f, z1t = tz + td * 0.5f;
        addQuadToMesh(pts, faces, x0t, ty, z0t, x1t, ty, z0t, x1t, ty, z1t, x0t, ty, z1t);
        addQuadToMesh(pts, faces, x0b, by, z1b, x1b, by, z1b, x1b, by, z0b, x0b, by, z0b);
        addQuadToMesh(pts, faces, x0b, by, z1b, x1b, by, z1b, x1t, ty, z1t, x0t, ty, z1t);
        addQuadToMesh(pts, faces, x1b, by, z0b, x0b, by, z0b, x0t, ty, z0t, x1t, ty, z0t);
        addQuadToMesh(pts, faces, x0b, by, z0b, x0b, by, z1b, x0t, ty, z1t, x0t, ty, z0t);
        addQuadToMesh(pts, faces, x1b, by, z1b, x1b, by, z0b, x1t, ty, z0t, x1t, ty, z1t);
    }

    private static void appendAngledPanel(List<Float> pts, List<Integer> faces,
                                          float bx0, float by0, float bz0, float bx1, float by1, float bz1,
                                          float tx0, float ty0, float tz0, float tx1, float ty1, float tz1,
                                          float thickness) {
        float halfT = thickness * 0.5f;
        addQuadToMesh(pts, faces, bx0, by0, bz0 + halfT, bx1, by1, bz1 + halfT, tx1, ty1, tz1 + halfT, tx0, ty0, tz0 + halfT);
        addQuadToMesh(pts, faces, bx1, by1, bz1 - halfT, bx0, by0, bz0 - halfT, tx0, ty0, tz0 - halfT, tx1, ty1, tz1 - halfT);
        addQuadToMesh(pts, faces, tx0, ty0, tz0 + halfT, tx1, ty1, tz1 + halfT, tx1, ty1, tz1 - halfT, tx0, ty0, tz0 - halfT);
        addQuadToMesh(pts, faces, bx0, by0, bz0 - halfT, bx0, by0, bz0 + halfT, tx0, ty0, tz0 + halfT, tx0, ty0, tz0 - halfT);
        addQuadToMesh(pts, faces, bx1, by1, bz1 + halfT, bx1, by1, bz1 - halfT, tx1, ty1, tz1 - halfT, tx1, ty1, tz1 + halfT);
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
