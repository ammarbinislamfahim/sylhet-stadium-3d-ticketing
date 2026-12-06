package com.sics.desktop.view;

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
import java.util.List;

/**
 * High-detail procedural JavaFX 3D geometry and Graphics2D texture factory
 * for Sylhet International Cricket Stadium (SICS) using the Nocturnal Architectural palette.
 */
public final class SicsMeshFactory {

    private SicsMeshFactory() {
    }

    public static Image createStripedOutfieldTexture(int width, int height) {
        WritableImage img = new WritableImage(width, height);
        PixelWriter pw = img.getPixelWriter();
        double cx = width * 0.5;
        double cy = height * 0.5;

        for (int y = 0; y < height; y++) {
            int stripe = (y / 16) % 2;
            Color turf = stripe == 0 ? ThemeTokens.TURF_DARK : ThemeTokens.TURF_LIGHT;
            for (int x = 0; x < width; x++) {
                double nx = (x - cx) / (width * 0.475);
                double ny = (y - cy) / (height * 0.475);
                double r2 = nx * nx + ny * ny;

                double ix = (x - cx) / (width * 0.21);
                double iy = (y - cy) / (height * 0.195);
                double ir2 = ix * ix + iy * iy;

                if (r2 > 0.986 && r2 < 1.008) {
                    pw.setColor(x, y, Color.rgb(214, 222, 212));
                } else if (ir2 > 0.962 && ir2 < 1.028) {
                    pw.setColor(x, y, Color.rgb(192, 206, 190));
                } else if (r2 <= 1.0) {
                    double radialShade = 1.0 - 0.14 * Math.min(1.0, r2);
                    pw.setColor(x, y, turf.deriveColor(0, 1.0, radialShade, 1.0));
                } else {
                    pw.setColor(x, y, ThemeTokens.TURF_APRON);
                }
            }
        }
        return img;
    }

    public static Image createLedBannerTexture(int width, int height, String message) {
        BufferedImage buf = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = buf.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        g.setColor(new java.awt.Color(14, 16, 22));
        g.fillRect(0, 0, width, height);

        // Subtle architectural gold hairline trim top & bottom
        g.setColor(new java.awt.Color(232, 168, 44));
        g.fillRect(0, 0, width, Math.max(2, height / 22));
        g.fillRect(0, height - Math.max(2, height / 22), width, Math.max(2, height / 22));

        int fontSize = Math.max(16, (int) (height * 0.42));
        g.setFont(new Font("SansSerif", Font.BOLD, fontSize));
        int baseline = (height + fontSize) / 2 - Math.max(3, fontSize / 6);

        String text = message + "     •     " + message + "     •     ";
        int x = 24;
        for (int i = 0; i < text.length() && x < width - 20; i++) {
            char ch = text.charAt(i);
            if (ch == '৳' || ch == '•' || Character.isDigit(ch)) {
                g.setColor(new java.awt.Color(246, 190, 66));
            } else {
                g.setColor(new java.awt.Color(236, 238, 242));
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
                0, 0, new java.awt.Color(14, 18, 26),
                width, height, new java.awt.Color(24, 30, 42));
        g.setPaint(gp);
        g.fillRect(0, 0, width, height);

        g.setColor(new java.awt.Color(232, 168, 44));
        g.drawRect(6, 6, width - 12, height - 12);

        g.setColor(new java.awt.Color(246, 190, 66));
        g.setFont(new Font("SansSerif", Font.BOLD, height / 6));
        g.drawString("SYLHET INT'L CRICKET STADIUM", 24, height / 3);

        g.setColor(new java.awt.Color(242, 244, 248));
        g.setFont(new Font("SansSerif", Font.BOLD, height / 7));
        g.drawString(matchTitle, 24, (int) (height * 0.60));

        g.setColor(new java.awt.Color(156, 163, 175));
        g.setFont(new Font("SansSerif", Font.PLAIN, height / 8));
        g.drawString("Seat Sightline & Ticketing  •  BDT ৳200 – ৳2,000", 24, (int) (height * 0.84));
        g.dispose();

        WritableImage out = new WritableImage(width, height);
        int[] argb = buf.getRGB(0, 0, width, height, null, 0, width);
        out.getPixelWriter().setPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), argb, 0, width);
        return out;
    }

    /**
     * Builds a sculpted stadium chair TriangleMesh (cushion, tilted backrest, armrests, pedestal).
     * Local origin (0,0,0) = seat cushion center; pedestal rests at y = -0.42m (exact tread surface);
     * +Z faces forward toward the pitch, -Z is the backrest.
     */
    public static TriangleMesh createSculptedSeatMesh() {
        TriangleMesh mesh = new TriangleMesh();
        List<Float> pts = new ArrayList<>();
        List<Integer> faces = new ArrayList<>();
        mesh.getTexCoords().addAll(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f);

        appendBoxToMesh(pts, faces, 0f, -0.24f, 0f, 0.22f, 0.36f, 0.22f);      // pedestal
        appendBoxToMesh(pts, faces, 0f, -0.02f, 0.04f, 0.56f, 0.11f, 0.48f);   // seat cushion
        appendBoxToMesh(pts, faces, 0f, 0.28f, -0.20f, 0.54f, 0.52f, 0.10f);   // backrest
        appendBoxToMesh(pts, faces, -0.30f, 0.11f, 0.02f, 0.07f, 0.17f, 0.44f);// left armrest
        appendBoxToMesh(pts, faces,  0.30f, 0.11f, 0.02f, 0.07f, 0.17f, 0.44f);// right armrest

        for (float f : pts) mesh.getPoints().addAll(f);
        for (int f : faces) mesh.getFaces().addAll(f);
        return mesh;
    }

    public static TriangleMesh createGreenGalleryMatMesh() {
        TriangleMesh mesh = new TriangleMesh();
        List<Float> pts = new ArrayList<>();
        List<Integer> faces = new ArrayList<>();
        mesh.getTexCoords().addAll(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f);
        appendBoxToMesh(pts, faces, 0f, -0.34f, 0f, 0.84f, 0.16f, 0.66f);
        for (float f : pts) mesh.getPoints().addAll(f);
        for (int f : faces) mesh.getFaces().addAll(f);
        return mesh;
    }

    public static Group buildStaticArchitectureGroup(List<MeshView> scrollingLedRibbons) {
        Group root = new Group();
        root.getChildren().addAll(
                buildTerrainAndPitch(),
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

    private static Group buildAllSteppedRiserStands() {
        Group g = new Group();
        PhongMaterial concreteRiserMat = new PhongMaterial(ThemeTokens.CONCRETE_RISER);
        PhongMaterial upperDeckMat = new PhongMaterial(ThemeTokens.CONCRETE_UPPER);
        PhongMaterial grassStepMat = new PhongMaterial(ThemeTokens.GREEN_GALLERY_TURF);
        PhongMaterial railMat = new PhongMaterial(Color.rgb(138, 146, 160));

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
                        spec.getYBase() + 0.1, spec.getYBase() + 0.85, 24, false));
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
        int segs = spec.isLinearNorthWing() ? 8 : 22;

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

    private static Group buildTerrainAndPitch() {
        Group g = new Group();

        Box ground = new Box(420, 0.4, 420);
        ground.setTranslateY(-0.25);
        ground.setMaterial(new PhongMaterial(ThemeTokens.TERRAIN_BASE));
        g.getChildren().add(ground);

        // Smooth contoured surrounding Lakatura hillock slopes (replaces blocky green boxes)
        PhongMaterial hillMat = new PhongMaterial(ThemeTokens.TERRAIN_HILL);
        MeshView nwSlope = new MeshView(createContouredHillMesh(-132, -88, 62, 56, 22));
        nwSlope.setMaterial(hillMat);
        nwSlope.setCullFace(CullFace.NONE);

        MeshView swSlope = new MeshView(createContouredHillMesh(-138, 42, 54, 62, 16));
        swSlope.setMaterial(hillMat);
        swSlope.setCullFace(CullFace.NONE);

        MeshView eastSlope = new MeshView(createContouredHillMesh(138, -28, 48, 72, 14));
        eastSlope.setMaterial(hillMat);
        eastSlope.setCullFace(CullFace.NONE);
        g.getChildren().addAll(nwSlope, swSlope, eastSlope);

        // Oval mowed outfield disc
        Cylinder outfield = new Cylinder(1.0, 0.16, 72);
        outfield.setScaleX(SylhetStadiumBlueprint.FIELD_RADIUS_X + 3.0);
        outfield.setScaleZ(SylhetStadiumBlueprint.FIELD_RADIUS_Z + 3.0);
        outfield.setTranslateY(0.02);
        PhongMaterial turfMat = new PhongMaterial();
        turfMat.setDiffuseMap(createStripedOutfieldTexture(512, 512));
        outfield.setMaterial(turfMat);
        g.getChildren().add(outfield);

        // Center pitch square with 5 muted clay strips
        Box square = new Box(16.5, 0.05, 22.8);
        square.setTranslateY(0.11);
        square.setMaterial(new PhongMaterial(ThemeTokens.PITCH_SQUARE));
        g.getChildren().add(square);

        PhongMaterial stripMat = new PhongMaterial(ThemeTokens.PITCH_CLAY);
        for (int i = -2; i <= 2; i++) {
            Box strip = new Box(2.65, 0.06, SylhetStadiumBlueprint.PITCH_LENGTH);
            strip.setTranslateX(i * 3.15);
            strip.setTranslateY(0.13);
            strip.setMaterial(stripMat);
            g.getChildren().add(strip);
        }

        PhongMaterial whiteMat = new PhongMaterial(Color.rgb(220, 224, 218));
        PhongMaterial stumpMat = new PhongMaterial(Color.rgb(212, 186, 122));
        for (int endSign : new int[]{-1, 1}) {
            Box crease = new Box(3.66, 0.07, 0.12);
            crease.setTranslateY(0.14);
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

    private static Group buildGrandStandNorth() {
        Group g = new Group();
        PhongMaterial concrete = new PhongMaterial(ThemeTokens.ARCH_SHELL);
        PhongMaterial darkRecess = new PhongMaterial(ThemeTokens.ARCH_TRIM);
        PhongMaterial vipGlow = new PhongMaterial(Color.rgb(52, 82, 108));
        vipGlow.setSelfIlluminationMap(createLedBannerTexture(512, 64, "VIP HOSPITALITY"));
        PhongMaterial redRoofMat = new PhongMaterial(ThemeTokens.GRAND_STAND_ROOF);

        Box spine = new Box(98.0, 14.2, 8.0);
        spine.setTranslateY(7.1);
        spine.setTranslateZ(-96.5);
        spine.setMaterial(concrete);
        g.getChildren().add(spine);

        Box sightscreen = new Box(22.0, 6.4, 1.2);
        sightscreen.setTranslateY(3.2);
        sightscreen.setTranslateZ(-75.2);
        sightscreen.setMaterial(darkRecess);
        g.getChildren().add(sightscreen);

        // Right-side-up VIP glazing panel facing South (+Z)
        MeshView vipPanel = new MeshView(createVerticalQuadMesh(88.0, 3.0));
        vipPanel.setTranslateY(12.8);
        vipPanel.setTranslateZ(-92.3);
        vipPanel.setMaterial(vipGlow);
        vipPanel.setCullFace(CullFace.NONE);
        g.getChildren().add(vipPanel);

        for (int side : new int[]{-1, 1}) {
            for (int c = 0; c < 4; c++) {
                Box col = new Box(1.1, 8.6, 1.1);
                col.setTranslateX(side * (16.0 + c * 9.0));
                col.setTranslateY(4.3);
                col.setTranslateZ(-85.0);
                col.setMaterial(darkRecess);
                g.getChildren().add(col);
            }
        }

        for (int i = -5; i <= 5; i++) {
            boolean center = (i == 0);
            double w = center ? 12.0 : 8.4;
            double h = center ? 4.8 : 3.4;
            MeshView gable = new MeshView(createGablePrismMesh(w, h, 14.0));
            gable.setMaterial(redRoofMat);
            gable.setCullFace(CullFace.NONE);
            gable.setTranslateX(i * 8.6);
            gable.setTranslateY(14.6);
            gable.setTranslateZ(-93.2);
            g.getChildren().add(gable);
        }
        return g;
    }

    private static Group buildMediaCenterSouth() {
        Group g = new Group();
        PhongMaterial whiteFrame = new PhongMaterial(ThemeTokens.ARCH_SHELL);
        PhongMaterial darkSight = new PhongMaterial(ThemeTokens.ARCH_TRIM);
        PhongMaterial glassBodyMat = new PhongMaterial(Color.rgb(34, 48, 62));
        PhongMaterial terracotta = new PhongMaterial(Color.rgb(122, 62, 44));

        Box leftWall = new Box(2.4, 17.0, 15.0);
        leftWall.setTranslateX(-23.0);
        leftWall.setTranslateY(8.5);
        leftWall.setTranslateZ(82.5);
        leftWall.setMaterial(whiteFrame);

        Box rightWall = new Box(2.4, 17.0, 15.0);
        rightWall.setTranslateX(23.0);
        rightWall.setTranslateY(8.5);
        rightWall.setTranslateZ(82.5);
        rightWall.setMaterial(whiteFrame);

        Box roofSlab = new Box(48.4, 1.8, 16.5);
        roofSlab.setTranslateY(16.9);
        roofSlab.setTranslateZ(82.0);
        roofSlab.setMaterial(whiteFrame);

        Box midSlab = new Box(45.0, 1.2, 13.5);
        midSlab.setTranslateY(5.8);
        midSlab.setTranslateZ(82.5);
        midSlab.setMaterial(whiteFrame);

        Box sightWall = new Box(20.0, 5.2, 1.2);
        sightWall.setTranslateY(2.6);
        sightWall.setTranslateZ(76.0);
        sightWall.setMaterial(darkSight);

        Box glassBody = new Box(43.0, 6.2, 10.6);
        glassBody.setTranslateY(9.6);
        glassBody.setTranslateZ(83.0);
        glassBody.setMaterial(glassBodyMat);

        // Right-side-up illuminated Media Center fascia facing North (-Z) toward the field
        PhongMaterial mediaSignMat = new PhongMaterial();
        Image mediaImg = createLedBannerTexture(512, 64, "MEDIA CENTER & BROADCAST");
        mediaSignMat.setDiffuseMap(mediaImg);
        mediaSignMat.setSelfIlluminationMap(mediaImg);
        MeshView mediaSignQuad = new MeshView(createVerticalQuadMesh(42.0, 2.2));
        mediaSignQuad.setTranslateY(11.6);
        mediaSignQuad.setTranslateZ(77.4);
        mediaSignQuad.setRotationAxis(Rotate.Y_AXIS);
        mediaSignQuad.setRotate(180.0);
        mediaSignQuad.setMaterial(mediaSignMat);
        mediaSignQuad.setCullFace(CullFace.NONE);

        Box rearCore = new Box(14.0, 15.5, 4.5);
        rearCore.setTranslateY(7.75);
        rearCore.setTranslateZ(91.5);
        rearCore.setMaterial(terracotta);

        g.getChildren().addAll(leftWall, rightWall, roofSlab, midSlab, sightWall, glassBody, mediaSignQuad, rearCore);

        for (int i = -5; i <= 5; i++) {
            Box rib = new Box(0.55, 3.8, 1.2);
            rib.setTranslateX(i * 3.8);
            rib.setTranslateY(14.5);
            rib.setTranslateZ(76.2);
            rib.setMaterial(whiteFrame);
            g.getChildren().add(rib);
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

            Box col = new Box(1.1, 9.2, 1.1);
            col.setTranslateX(78.2 * Math.cos(rad));
            col.setTranslateY(4.6);
            col.setTranslateZ(86.2 * Math.sin(rad));
            col.setMaterial(colMat);

            Cylinder mast = new Cylinder(0.22, 9.5, 8);
            mast.setTranslateX(85.8 * Math.cos(rad));
            mast.setTranslateY(15.6);
            mast.setTranslateZ(93.8 * Math.sin(rad));
            mast.setMaterial(steelPole);

            MeshView canopy = new MeshView(createConicalTensileBayMesh(7.4, 6.6, 3.8));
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
        int segments = 20;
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

        PhongMaterial brick = new PhongMaterial(Color.rgb(102, 62, 44));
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
            Cylinder post = new Cylinder(0.38, 11.0, 8);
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
        Image screenImg = createGiantScreenTexture(640, 220, "BPL T20 • SYLHET STRIKERS vs RANGPUR RIDERS");
        ledMat.setDiffuseMap(screenImg);
        ledMat.setSelfIlluminationMap(screenImg);

        // Right-side-up Quad placed cleanly 0.68m in front of the cabinet toward the pitch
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
                "SYLHET INTERNATIONAL CRICKET STADIUM   •   GRAND STAND ৳2,000   •   CLUB HOUSE ৳500–৳600   •   SHAHEED ABU SAYED ৳250   •   GREEN GALLERY ৳200");
        PhongMaterial ribbonMat = new PhongMaterial();
        ribbonMat.setDiffuseMap(bannerImg);
        ribbonMat.setSelfIlluminationMap(bannerImg);

        MeshView perimeterRibbon = new MeshView(createCurvedRibbonMesh(0, 360, 63.2, 71.2, 0.05, 1.15, 72, true));
        perimeterRibbon.setMaterial(ribbonMat);
        perimeterRibbon.setCullFace(CullFace.NONE);

        MeshView upperFasciaRibbon = new MeshView(createCurvedRibbonMesh(-56, 59, 76.6, 84.6, 8.35, 9.55, 36, true));
        upperFasciaRibbon.setMaterial(ribbonMat);
        upperFasciaRibbon.setCullFace(CullFace.NONE);

        MeshView northWestRibbon = new MeshView(createLinearRibbonMesh(-45, -13, -84.4, 7.55, 8.70));
        northWestRibbon.setMaterial(ribbonMat);
        northWestRibbon.setCullFace(CullFace.NONE);

        MeshView northEastRibbon = new MeshView(createLinearRibbonMesh(13, 45, -84.4, 7.55, 8.70));
        northEastRibbon.setMaterial(ribbonMat);
        northEastRibbon.setCullFace(CullFace.NONE);

        scrollingRibbonsOut.add(perimeterRibbon);
        scrollingRibbonsOut.add(upperFasciaRibbon);
        scrollingRibbonsOut.add(northWestRibbon);
        scrollingRibbonsOut.add(northEastRibbon);

        g.getChildren().addAll(perimeterRibbon, upperFasciaRibbon, northWestRibbon, northEastRibbon);
        return g;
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
        mesh.getPoints().addAll(
                -hw,  hh, 0f,
                -hw, -hh, 0f,
                 hw,  hh, 0f,
                 hw, -hh, 0f
        );
        mesh.getTexCoords().addAll(0f, 0f, 0f, 1f, 1f, 0f, 1f, 1f);
        mesh.getFaces().addAll(0, 0, 1, 1, 2, 2, 2, 2, 1, 1, 3, 3);
        return mesh;
    }

    private static TriangleMesh createContouredHillMesh(double cx, double cz, double rx, double rz, double peakHeight) {
        TriangleMesh mesh = new TriangleMesh();
        int rings = 6;
        int segs = 16;
        for (int r = 0; r < rings; r++) {
            double rt = (double) r / (rings - 1); // 0 = crest, 1 = base
            double radX = rx * rt;
            double radZ = rz * rt;
            double y = peakHeight * Math.pow(Math.cos(rt * Math.PI * 0.5), 1.4) - 0.3;
            for (int s = 0; s < segs; s++) {
                double a = 2.0 * Math.PI * s / segs;
                mesh.getPoints().addAll((float) (cx + radX * Math.cos(a)), (float) y, (float) (cz + radZ * Math.sin(a)));
                mesh.getTexCoords().addAll((float) s / segs, (float) rt);
            }
        }
        for (int r = 0; r < rings - 1; r++) {
            for (int s = 0; s < segs; s++) {
                int sNext = (s + 1) % segs;
                int p0 = r * segs + s;
                int p1 = r * segs + sNext;
                int p2 = (r + 1) * segs + s;
                int p3 = (r + 1) * segs + sNext;
                mesh.getFaces().addAll(p0, p0, p2, p2, p1, p1);
                mesh.getFaces().addAll(p1, p1, p2, p2, p3, p3);
            }
        }
        return mesh;
    }

    public static Group buildFloodlightTowers() {
        Group towers = new Group();
        PhongMaterial trussMat = new PhongMaterial(Color.rgb(118, 126, 138));
        PhongMaterial headMat = new PhongMaterial(Color.rgb(245, 240, 224));
        headMat.setSelfIlluminationMap(createLedBannerTexture(64, 64, "•••••"));

        for (double[] spec : SylhetStadiumBlueprint.FLOODLIGHT_TOWERS) {
            Group tower = new Group();
            double x = spec[0], yBase = spec[1], z = spec[2], height = spec[3];

            for (double ox : new double[]{-1.1, 1.1}) {
                for (double oz : new double[]{-1.1, 1.1}) {
                    Cylinder leg = new Cylinder(0.16, height, 6);
                    leg.setTranslateX(x + ox);
                    leg.setTranslateY(yBase + height * 0.5);
                    leg.setTranslateZ(z + oz);
                    leg.setMaterial(trussMat);
                    tower.getChildren().add(leg);
                }
            }
            for (int ring = 1; ring <= 6; ring++) {
                Box brace = new Box(2.4, 0.22, 2.4);
                brace.setTranslateX(x);
                brace.setTranslateY(yBase + (height / 6.5) * ring);
                brace.setTranslateZ(z);
                brace.setMaterial(trussMat);
                tower.getChildren().add(brace);
            }

            Box lampPanel = new Box(9.6, 5.8, 1.1);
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

        mesh.getPoints().addAll(0f, h, 0f, -w, 0f, -d, w, 0f, -d, w, 0f, d, -w, 0f, d);
        mesh.getTexCoords().addAll(0.5f, 0.5f, 0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f);
        mesh.getFaces().addAll(0, 0, 1, 1, 2, 2, 0, 0, 2, 2, 3, 3, 0, 0, 3, 3, 4, 4, 0, 0, 4, 4, 1, 1);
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

    private static void appendBoxToMesh(List<Float> pts, List<Integer> faces,
                                        float cx, float cy, float cz, float sx, float sy, float sz) {
        float hx = sx * 0.5f, hy = sy * 0.5f, hz = sz * 0.5f;
        float x0 = cx - hx, x1 = cx + hx;
        float y0 = cy - hy, y1 = cy + hy;
        float z0 = cz - hz, z1 = cz + hz;
        addQuadToMesh(pts, faces, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1);
        addQuadToMesh(pts, faces, x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0);
        addQuadToMesh(pts, faces, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        addQuadToMesh(pts, faces, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0);
        addQuadToMesh(pts, faces, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        addQuadToMesh(pts, faces, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1);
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
