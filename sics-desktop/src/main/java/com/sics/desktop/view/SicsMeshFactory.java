package com.sics.desktop.view;

import com.sics.core.stadium.SylhetStadiumBlueprint;
import javafx.scene.Group;
import javafx.scene.image.Image;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Box;
import javafx.scene.shape.CullFace;
import javafx.scene.shape.Cylinder;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;

import java.util.Map;

/**
 * Procedural JavaFX 3D geometry and texture factory for Sylhet International Cricket Stadium (SICS).
 * All world geometry uses Y-up, -Z = North (Grand Stand), +Z = South (Media Center), +X = East.
 */
public final class SicsMeshFactory {

    private static final Map<Character, String[]> FONT_5X7 = Map.ofEntries(
            Map.entry('A', new String[]{"01110","10001","10001","11111","10001","10001","10001"}),
            Map.entry('B', new String[]{"11110","10001","10001","11110","10001","10001","11110"}),
            Map.entry('C', new String[]{"01111","10000","10000","10000","10000","10000","01111"}),
            Map.entry('D', new String[]{"11110","10001","10001","10001","10001","10001","11110"}),
            Map.entry('E', new String[]{"11111","10000","10000","11110","10000","10000","11111"}),
            Map.entry('F', new String[]{"11111","10000","10000","11110","10000","10000","10000"}),
            Map.entry('G', new String[]{"01111","10000","10000","10111","10001","10001","01110"}),
            Map.entry('H', new String[]{"10001","10001","10001","11111","10001","10001","10001"}),
            Map.entry('I', new String[]{"11111","00100","00100","00100","00100","00100","11111"}),
            Map.entry('K', new String[]{"10001","10010","10100","11000","10100","10010","10001"}),
            Map.entry('L', new String[]{"10000","10000","10000","10000","10000","10000","11111"}),
            Map.entry('M', new String[]{"10001","11011","10101","10101","10001","10001","10001"}),
            Map.entry('N', new String[]{"10001","11001","10101","10011","10001","10001","10001"}),
            Map.entry('O', new String[]{"01110","10001","10001","10001","10001","10001","01110"}),
            Map.entry('P', new String[]{"11110","10001","10001","11110","10000","10000","10000"}),
            Map.entry('R', new String[]{"11110","10001","10001","11110","10100","10010","10001"}),
            Map.entry('S', new String[]{"01111","10000","10000","01110","00001","00001","11110"}),
            Map.entry('T', new String[]{"11111","00100","00100","00100","00100","00100","00100"}),
            Map.entry('U', new String[]{"10001","10001","10001","10001","10001","10001","01110"}),
            Map.entry('V', new String[]{"10001","10001","10001","10001","10001","01010","00100"}),
            Map.entry('W', new String[]{"10001","10001","10001","10101","10101","11011","10001"}),
            Map.entry('Y', new String[]{"10001","10001","01010","00100","00100","00100","00100"}),
            Map.entry('0', new String[]{"01110","10011","10101","10101","11001","10001","01110"}),
            Map.entry('1', new String[]{"00100","01100","00100","00100","00100","00100","01110"}),
            Map.entry('2', new String[]{"01110","10001","00001","00110","01000","10000","11111"}),
            Map.entry('5', new String[]{"11111","10000","11110","00001","00001","10001","01110"}),
            Map.entry('6', new String[]{"01110","10000","11110","10001","10001","10001","01110"}),
            Map.entry(',', new String[]{"00000","00000","00000","00000","00100","00100","01000"}),
            Map.entry('•', new String[]{"00000","00000","01110","01110","01110","00000","00000"}),
            Map.entry('৳', new String[]{"01100","00100","11111","00100","00110","00101","01110"}),
            Map.entry(' ', new String[]{"00000","00000","00000","00000","00000","00000","00000"})
    );

    private SicsMeshFactory() {
    }

    public static Image createStripedOutfieldTexture(int width, int height) {
        WritableImage img = new WritableImage(width, height);
        PixelWriter pw = img.getPixelWriter();
        double cx = width * 0.5;
        double cy = height * 0.5;

        for (int y = 0; y < height; y++) {
            int stripe = (y / 14) % 2;
            Color turf = stripe == 0 ? Color.rgb(66, 148, 52) : Color.rgb(82, 166, 62);
            for (int x = 0; x < width; x++) {
                double nx = (x - cx) / (width * 0.48);
                double ny = (y - cy) / (height * 0.48);
                double r2 = nx * nx + ny * ny;

                // Inner 30-yard fielding circle
                double ix = (x - cx) / (width * 0.21);
                double iy = (y - cy) / (height * 0.20);
                double ir2 = ix * ix + iy * iy;

                if (r2 > 0.985 && r2 < 1.01) {
                    pw.setColor(x, y, Color.WHITESMOKE);
                } else if (ir2 > 0.96 && ir2 < 1.03) {
                    pw.setColor(x, y, Color.rgb(235, 245, 230));
                } else if (r2 <= 1.0) {
                    pw.setColor(x, y, turf);
                } else {
                    pw.setColor(x, y, Color.rgb(52, 112, 42));
                }
            }
        }
        return img;
    }

    public static Image createLedBannerTexture(int width, int height, String message) {
        WritableImage img = new WritableImage(width, height);
        PixelWriter pw = img.getPixelWriter();
        Color bg = Color.rgb(12, 24, 22);
        Color border = Color.rgb(245, 178, 36);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                boolean isEdge = y < 4 || y >= height - 4;
                pw.setColor(x, y, isEdge ? border : bg);
            }
        }
        int scale = Math.max(2, height / 14);
        int cursorX = 14;
        int startY = (height - 7 * scale) / 2;
        String upper = message.toUpperCase();
        for (int i = 0; i < upper.length() && cursorX + 6 * scale < width; i++) {
            String[] glyph = FONT_5X7.getOrDefault(upper.charAt(i), FONT_5X7.get(' '));
            Color fg = upper.charAt(i) == '৳' || Character.isDigit(upper.charAt(i))
                    ? Color.rgb(255, 206, 62)
                    : Color.rgb(242, 248, 245);
            for (int row = 0; row < 7; row++) {
                for (int col = 0; col < 5; col++) {
                    if (glyph[row].charAt(col) == '1') {
                        for (int sy = 0; sy < scale; sy++) {
                            for (int sx = 0; sx < scale; sx++) {
                                pw.setColor(cursorX + col * scale + sx, startY + row * scale + sy, fg);
                            }
                        }
                    }
                }
            }
            cursorX += 6 * scale;
        }
        return img;
    }

    public static Group buildStaticArchitectureGroup() {
        Group root = new Group();
        root.getChildren().addAll(
                buildTerrainAndPitch(),
                buildGrandStandNorth(),
                buildMediaCenterSouth(),
                buildEasternGalleryAndTensileCanopies(),
                createGreenGalleryHillockMesh(),
                buildGreenGalleryAccents(),
                buildWesternGalleryAndGiantScreen(),
                buildBoundaryPerimeterBoards()
        );
        return root;
    }

    private static Group buildTerrainAndPitch() {
        Group g = new Group();

        // Outer Lakatura tea-garden plateau
        Box ground = new Box(360, 0.4, 360);
        ground.setTranslateY(-0.25);
        ground.setMaterial(new PhongMaterial(Color.rgb(44, 92, 38)));
        g.getChildren().add(ground);

        // Surrounding green tea-estate hills
        PhongMaterial hillMat = new PhongMaterial(Color.rgb(52, 108, 42));
        double[][] hills = {
                {-135, 16, -90, 90, 32, 80},
                {-145, 13, 30, 80, 26, 95},
                {145, 12, -45, 70, 24, 110},
                {10, 10, 145, 150, 20, 60}
        };
        for (double[] h : hills) {
            Box mound = new Box(h[3], h[4], h[5]);
            mound.setTranslateX(h[0]);
            mound.setTranslateY(h[1] * 0.4);
            mound.setTranslateZ(h[2]);
            mound.setMaterial(hillMat);
            g.getChildren().add(mound);
        }

        // Oval mowed outfield disc
        Cylinder outfield = new Cylinder(1.0, 0.16, 64);
        outfield.setScaleX(SylhetStadiumBlueprint.FIELD_RADIUS_X + 3.0);
        outfield.setScaleZ(SylhetStadiumBlueprint.FIELD_RADIUS_Z + 3.0);
        outfield.setTranslateY(0.02);
        PhongMaterial turfMat = new PhongMaterial();
        turfMat.setDiffuseMap(createStripedOutfieldTexture(512, 512));
        outfield.setMaterial(turfMat);
        g.getChildren().add(outfield);

        // Center pitch square with 5 cricket strips
        Box square = new Box(16.0, 0.05, 22.5);
        square.setTranslateY(0.11);
        square.setMaterial(new PhongMaterial(Color.rgb(120, 170, 74)));
        g.getChildren().add(square);

        PhongMaterial stripMat = new PhongMaterial(Color.rgb(206, 186, 134));
        for (int i = -2; i <= 2; i++) {
            Box strip = new Box(2.6, 0.06, SylhetStadiumBlueprint.PITCH_LENGTH);
            strip.setTranslateX(i * 3.1);
            strip.setTranslateY(0.13);
            strip.setMaterial(stripMat);
            g.getChildren().add(strip);
        }

        // White creases + stumps on main center pitch
        PhongMaterial whiteMat = new PhongMaterial(Color.WHITESMOKE);
        for (int endSign : new int[]{-1, 1}) {
            Box crease = new Box(3.6, 0.07, 0.12);
            crease.setTranslateY(0.14);
            crease.setTranslateZ(endSign * 8.8);
            crease.setMaterial(whiteMat);
            g.getChildren().add(crease);

            for (int s = -1; s <= 1; s++) {
                Cylinder stump = new Cylinder(0.04, 0.72, 6);
                stump.setTranslateX(s * 0.11);
                stump.setTranslateY(0.48);
                stump.setTranslateZ(endSign * 10.06);
                stump.setMaterial(new PhongMaterial(Color.rgb(225, 198, 130)));
                g.getChildren().add(stump);
            }
        }
        return g;
    }

    private static Group buildGrandStandNorth() {
        Group g = new Group();
        PhongMaterial concrete = new PhongMaterial(Color.rgb(228, 229, 224));
        PhongMaterial darkRecess = new PhongMaterial(Color.rgb(34, 42, 46));
        PhongMaterial glassMat = new PhongMaterial(Color.rgb(74, 118, 138));
        PhongMaterial redRoofMat = new PhongMaterial(Color.rgb(168, 44, 38));

        // Main Grand Stand structural spine at North (-Z)
        Box spine = new Box(96.0, 14.0, 12.0);
        spine.setTranslateY(7.0);
        spine.setTranslateZ(-93.5);
        spine.setMaterial(concrete);
        g.getChildren().add(spine);

        // Central black sightscreen recess
        Box sightscreen = new Box(22.0, 6.2, 1.0);
        sightscreen.setTranslateY(3.2);
        sightscreen.setTranslateZ(-75.2);
        sightscreen.setMaterial(darkRecess);
        g.getChildren().add(sightscreen);

        // VIP hospitality glass band
        Box vipGlass = new Box(84.0, 3.6, 1.5);
        vipGlass.setTranslateY(11.6);
        vipGlass.setTranslateZ(-87.0);
        vipGlass.setMaterial(glassMat);
        g.getChildren().add(vipGlass);

        // Stepped concrete bases for East & West Lower/Upper Grand Stand wings
        for (int side : new int[]{-1, 1}) {
            Box lowerBase = new Box(32.0, 4.5, 9.0);
            lowerBase.setTranslateX(side * 29.0);
            lowerBase.setTranslateY(2.25);
            lowerBase.setTranslateZ(-80.0);
            lowerBase.setMaterial(concrete);
            g.getChildren().add(lowerBase);

            Box upperDeck = new Box(32.0, 2.0, 8.0);
            upperDeck.setTranslateX(side * 29.0);
            upperDeck.setTranslateY(7.6);
            upperDeck.setTranslateZ(-87.5);
            upperDeck.setMaterial(concrete);
            g.getChildren().add(upperDeck);
        }

        // Signature 11 red terracotta pitched gable roofs (5 West + 1 central taller + 5 East)
        for (int i = -5; i <= 5; i++) {
            boolean center = (i == 0);
            double w = center ? 12.0 : 8.4;
            double h = center ? 4.8 : 3.4;
            MeshView gable = new MeshView(createGablePrismMesh(w, h, 16.0));
            gable.setMaterial(redRoofMat);
            gable.setCullFace(CullFace.NONE);
            gable.setTranslateX(i * 8.6);
            gable.setTranslateY(14.0);
            gable.setTranslateZ(-91.5);
            g.getChildren().add(gable);
        }
        return g;
    }

    private static Group buildMediaCenterSouth() {
        Group g = new Group();
        PhongMaterial whiteFrame = new PhongMaterial(Color.rgb(236, 238, 234));
        PhongMaterial darkSight = new PhongMaterial(Color.rgb(28, 32, 34));
        PhongMaterial glass = new PhongMaterial(Color.rgb(58, 92, 108));
        PhongMaterial terracotta = new PhongMaterial(Color.rgb(166, 86, 58));

        // White cantilevered trapezoidal portal frame at South (+Z)
        Box leftWall = new Box(2.4, 16.5, 15.0);
        leftWall.setTranslateX(-22.5);
        leftWall.setTranslateY(8.25);
        leftWall.setTranslateZ(82.5);
        leftWall.setMaterial(whiteFrame);

        Box rightWall = new Box(2.4, 16.5, 15.0);
        rightWall.setTranslateX(22.5);
        rightWall.setTranslateY(8.25);
        rightWall.setTranslateZ(82.5);
        rightWall.setMaterial(whiteFrame);

        Box roofSlab = new Box(47.4, 1.8, 16.5);
        roofSlab.setTranslateY(16.4);
        roofSlab.setTranslateZ(82.0);
        roofSlab.setMaterial(whiteFrame);

        Box midSlab = new Box(44.0, 1.2, 13.5);
        midSlab.setTranslateY(5.6);
        midSlab.setTranslateZ(82.5);
        midSlab.setMaterial(whiteFrame);

        // Ground sightscreen + commentary glazing
        Box sightWall = new Box(20.0, 5.0, 1.2);
        sightWall.setTranslateY(2.6);
        sightWall.setTranslateZ(76.0);
        sightWall.setMaterial(darkSight);

        Box pressGlass = new Box(42.6, 6.2, 11.0);
        pressGlass.setTranslateY(9.3);
        pressGlass.setTranslateZ(83.0);
        pressGlass.setMaterial(glass);

        // Rear terracotta core
        Box rearCore = new Box(14.0, 15.0, 4.5);
        rearCore.setTranslateY(7.5);
        rearCore.setTranslateZ(91.0);
        rearCore.setMaterial(terracotta);

        g.getChildren().addAll(leftWall, rightWall, roofSlab, midSlab, sightWall, pressGlass, rearCore);

        // Top broadcast camera deck structural ribs
        for (int i = -5; i <= 5; i++) {
            Box rib = new Box(0.55, 3.6, 1.2);
            rib.setTranslateX(i * 3.8);
            rib.setTranslateY(14.2);
            rib.setTranslateZ(76.2);
            rib.setMaterial(whiteFrame);
            g.getChildren().add(rib);
        }
        return g;
    }

    private static Group buildEasternGalleryAndTensileCanopies() {
        Group g = new Group();
        PhongMaterial concrete = new PhongMaterial(Color.rgb(214, 216, 210));
        PhongMaterial fasciaWhite = new PhongMaterial(Color.rgb(240, 242, 238));
        PhongMaterial steelPole = new PhongMaterial(Color.rgb(92, 98, 104));
        PhongMaterial tensileMat = new PhongMaterial(Color.rgb(245, 246, 242));

        // Curved two-tier concrete gallery arc from -56 deg (NE) to +58 deg (SE)
        int bays = 16;
        double degStart = -56.0;
        double degEnd = 58.0;
        for (int i = 0; i < bays; i++) {
            double deg = degStart + (degEnd - degStart) * ((i + 0.5) / bays);
            double rad = Math.toRadians(deg);

            // Lower tier concrete wedge
            Box lowerTier = new Box(9.5, 4.2, 8.6);
            lowerTier.setTranslateX(72.5 * Math.cos(rad));
            lowerTier.setTranslateY(2.1);
            lowerTier.setTranslateZ(80.5 * Math.sin(rad));
            lowerTier.setRotate(-deg + 90.0);
            lowerTier.setMaterial(concrete);

            // Support columns + upper cantilevered tier
            Box col = new Box(1.1, 8.6, 1.1);
            col.setTranslateX(79.5 * Math.cos(rad));
            col.setTranslateY(4.3);
            col.setTranslateZ(87.5 * Math.sin(rad));
            col.setMaterial(concrete);

            Box upperTier = new Box(9.5, 2.2, 9.2);
            upperTier.setTranslateX(81.5 * Math.cos(rad));
            upperTier.setTranslateY(9.8);
            upperTier.setTranslateZ(89.5 * Math.sin(rad));
            upperTier.setRotate(-deg + 90.0);
            upperTier.setMaterial(fasciaWhite);

            // Vertical steel mast + conical white tensile fabric canopy bay
            Cylinder mast = new Cylinder(0.22, 7.0, 8);
            mast.setTranslateX(82.5 * Math.cos(rad));
            mast.setTranslateY(14.5);
            mast.setTranslateZ(90.5 * Math.sin(rad));
            mast.setMaterial(steelPole);

            MeshView canopy = new MeshView(createConicalTensileBayMesh(7.6, 6.8, 3.8));
            canopy.setTranslateX(81.0 * Math.cos(rad));
            canopy.setTranslateY(14.8);
            canopy.setTranslateZ(89.0 * Math.sin(rad));
            canopy.setRotate(-deg + 90.0);
            canopy.setMaterial(tensileMat);
            canopy.setCullFace(CullFace.NONE);

            g.getChildren().addAll(lowerTier, col, upperTier, mast, canopy);
        }
        return g;
    }

    public static MeshView createGreenGalleryHillockMesh() {
        TriangleMesh mesh = new TriangleMesh();
        int rings = 8;
        int segments = 18;
        double degStart = -168.0;
        double degEnd = -120.0;

        for (int r = 0; r < rings; r++) {
            double rt = (double) r / (rings - 1);
            double rx = 68.5 + rt * 25.0;
            double rz = 75.5 + rt * 25.0;
            double y = 1.0 + Math.sin(rt * Math.PI * 0.65) * 14.2;
            for (int c = 0; c < segments; c++) {
                double ct = (double) c / (segments - 1);
                double rad = Math.toRadians(degStart + (degEnd - degStart) * ct);
                float x = (float) (rx * Math.cos(rad));
                float z = (float) (rz * Math.sin(rad));
                mesh.getPoints().addAll(x, (float) y, z);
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
        view.setMaterial(new PhongMaterial(Color.rgb(74, 152, 58)));
        view.setCullFace(CullFace.NONE);
        return view;
    }

    private static Group buildGreenGalleryAccents() {
        Group g = new Group();
        // Hilltop white star tensile tent pavilion
        MeshView hillTent = new MeshView(createConicalTensileBayMesh(7.0, 7.0, 3.2));
        hillTent.setTranslateX(-86.0 * Math.cos(Math.toRadians(144)));
        hillTent.setTranslateX(-76.0);
        hillTent.setTranslateY(15.2);
        hillTent.setTranslateZ(-56.0);
        hillTent.setMaterial(new PhongMaterial(Color.rgb(245, 246, 242)));
        hillTent.setCullFace(CullFace.NONE);
        g.getChildren().add(hillTent);

        // Low retaining wall along Green Gallery field apron
        PhongMaterial brick = new PhongMaterial(Color.rgb(154, 92, 62));
        for (int i = 0; i < 8; i++) {
            double deg = -165.0 + i * 5.8;
            double rad = Math.toRadians(deg);
            Box wall = new Box(7.5, 1.3, 0.8);
            wall.setTranslateX(66.5 * Math.cos(rad));
            wall.setTranslateY(0.65);
            wall.setTranslateZ(73.5 * Math.sin(rad));
            wall.setRotate(-deg + 90.0);
            wall.setMaterial(brick);
            g.getChildren().add(wall);
        }
        return g;
    }

    private static Group buildWesternGalleryAndGiantScreen() {
        Group g = new Group();
        PhongMaterial concrete = new PhongMaterial(Color.rgb(210, 214, 208));
        PhongMaterial screenFrame = new PhongMaterial(Color.rgb(34, 38, 42));
        PhongMaterial steel = new PhongMaterial(Color.rgb(96, 102, 108));

        for (int i = 0; i < 8; i++) {
            double deg = 118.0 + (170.0 - 118.0) * ((i + 0.5) / 8.0);
            double rad = Math.toRadians(deg);
            Box wedge = new Box(9.5, 4.6, 9.5);
            wedge.setTranslateX(72.5 * Math.cos(rad));
            wedge.setTranslateY(2.3);
            wedge.setTranslateZ(80.5 * Math.sin(rad));
            wedge.setRotate(-deg + 90.0);
            wedge.setMaterial(concrete);
            g.getChildren().add(wedge);
        }

        // Giant LED Video Screen mounted above Western Gallery near Green Gallery edge
        double screenDeg = 171.0;
        double sRad = Math.toRadians(screenDeg);
        double sx = 78.0 * Math.cos(sRad);
        double sz = 85.0 * Math.sin(sRad);

        for (int p : new int[]{-5, 5}) {
            Cylinder post = new Cylinder(0.35, 9.5, 8);
            post.setTranslateX(sx);
            post.setTranslateY(4.75);
            post.setTranslateZ(sz + p);
            post.setMaterial(steel);
            g.getChildren().add(post);
        }

        Box screenCabinet = new Box(1.0, 7.6, 18.5);
        screenCabinet.setTranslateX(sx);
        screenCabinet.setTranslateY(11.6);
        screenCabinet.setTranslateZ(sz);
        screenCabinet.setRotate(-screenDeg);
        screenCabinet.setMaterial(screenFrame);

        Box screenFace = new Box(0.25, 6.4, 17.2);
        screenFace.setTranslateX(sx + 0.55);
        screenFace.setTranslateY(11.6);
        screenFace.setTranslateZ(sz);
        screenFace.setRotate(-screenDeg);
        PhongMaterial ledMat = new PhongMaterial();
        ledMat.setDiffuseMap(createLedBannerTexture(512, 128, "SYLHET INTL STADIUM • LIVE"));
        ledMat.setSelfIlluminationMap(ledMat.getDiffuseMap());
        screenFace.setMaterial(ledMat);

        g.getChildren().addAll(screenCabinet, screenFace);
        return g;
    }

    private static Group buildBoundaryPerimeterBoards() {
        Group g = new Group();
        PhongMaterial boardMat = new PhongMaterial();
        boardMat.setDiffuseMap(createLedBannerTexture(
                1024, 64, "SYLHET INTERNATIONAL CRICKET STADIUM • GRAND STAND ৳2,000 • CLUB HOUSE ৳500 • GREEN GALLERY ৳200"));
        boardMat.setSelfIlluminationMap(boardMat.getDiffuseMap());

        int count = 36;
        for (int i = 0; i < count; i++) {
            double deg = i * (360.0 / count);
            double rad = Math.toRadians(deg);
            Box cushion = new Box(9.6, 0.95, 0.55);
            cushion.setTranslateX(63.2 * Math.cos(rad));
            cushion.setTranslateY(0.48);
            cushion.setTranslateZ(71.2 * Math.sin(rad));
            cushion.setRotate(-deg + 90.0);
            cushion.setMaterial(boardMat);
            g.getChildren().add(cushion);
        }
        return g;
    }

    public static Group buildFloodlightTowers() {
        Group towers = new Group();
        PhongMaterial trussMat = new PhongMaterial(Color.rgb(176, 182, 188));
        PhongMaterial headMat = new PhongMaterial(Color.rgb(235, 240, 245));

        for (double[] spec : SylhetStadiumBlueprint.FLOODLIGHT_TOWERS) {
            Group tower = new Group();
            double x = spec[0];
            double yBase = spec[1];
            double z = spec[2];
            double height = spec[3];

            Cylinder mast = new Cylinder(1.0, height, 6);
            mast.setTranslateX(x);
            mast.setTranslateY(yBase + height * 0.5);
            mast.setTranslateZ(z);
            mast.setMaterial(trussMat);

            Box lampPanel = new Box(9.2, 6.2, 1.1);
            lampPanel.setTranslateX(x);
            lampPanel.setTranslateY(yBase + height + 1.5);
            lampPanel.setTranslateZ(z);
            double angleToCenter = Math.toDegrees(Math.atan2(-x, -z));
            lampPanel.setRotate(angleToCenter);
            lampPanel.setMaterial(headMat);

            tower.getChildren().addAll(mast, lampPanel);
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
                0f, h, 0f,     // 0: peak spire
                -w, 0f, -d,    // 1: corner NW
                w, 0f, -d,     // 2: corner NE
                w, 0f, d,      // 3: corner SE
                -w, 0f, d      // 4: corner SW
        );
        mesh.getTexCoords().addAll(0.5f, 0.5f, 0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f);
        mesh.getFaces().addAll(
                0, 0, 1, 1, 2, 2,
                0, 0, 2, 2, 3, 3,
                0, 0, 3, 3, 4, 4,
                0, 0, 4, 4, 1, 1
        );
        return mesh;
    }

    private static TriangleMesh createGablePrismMesh(double width, double height, double depth) {
        TriangleMesh mesh = new TriangleMesh();
        float hw = (float) (width * 0.5);
        float hd = (float) (depth * 0.5);
        float h = (float) height;

        mesh.getPoints().addAll(
                -hw, 0f, -hd, // 0
                hw, 0f, -hd,  // 1
                0f, h, -hd,   // 2
                -hw, 0f, hd,  // 3
                hw, 0f, hd,   // 4
                0f, h, hd     // 5
        );
        mesh.getTexCoords().addAll(0f, 0f, 1f, 0f, 0.5f, 1f);
        mesh.getFaces().addAll(
                0, 0, 1, 1, 2, 2, // back triangle
                3, 0, 5, 2, 4, 1, // front triangle
                0, 0, 2, 2, 5, 2,
                0, 0, 5, 2, 3, 0,
                1, 1, 4, 1, 5, 2,
                1, 1, 5, 2, 2, 2
        );
        return mesh;
    }
}
