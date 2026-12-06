package com.sics.desktop.view;

import com.sics.core.model.StandCategory;
import com.sics.core.stadium.SylhetStadiumBlueprint;
import javafx.scene.Group;
import javafx.scene.image.Image;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SicsMeshFactoryTest {

    @Test
    void buildsOutfieldSculptedSeatsSteppedRisersAndSicsArchitectureHeadlessly() {
        Image grassTex = SicsMeshFactory.createStripedOutfieldTexture(256, 256);
        assertEquals(256.0, grassTex.getWidth(), 0.1);
        assertEquals(256.0, grassTex.getHeight(), 0.1);

        Image bannerTex = SicsMeshFactory.createLedBannerTexture(
                1024, 64, "SYLHET INTERNATIONAL CRICKET STADIUM • GRAND STAND ৳2,000 • GREEN GALLERY ৳200");
        assertEquals(1024.0, bannerTex.getWidth(), 0.1);

        Image screenTex = SicsMeshFactory.createGiantScreenTexture(320, 128, "BPL T20");
        assertEquals(320.0, screenTex.getWidth(), 0.1);

        TriangleMesh sculptedSeat = SicsMeshFactory.createSculptedSeatMesh();
        assertTrue(sculptedSeat.getPoints().size() >= 120);
        assertTrue(sculptedSeat.getFaces().size() >= 120);

        TriangleMesh riser = SicsMeshFactory.createSteppedRiserMesh(
                SylhetStadiumBlueprint.getSpec(StandCategory.SHAHEED_ABU_SAYED));
        assertTrue(riser.getPoints().size() > 100);

        List<MeshView> ribbons = new ArrayList<>();
        Group architecture = SicsMeshFactory.buildStaticArchitectureGroup(ribbons);
        assertNotNull(architecture);
        assertEquals(4, ribbons.size());

        TriangleMesh tensile = SicsMeshFactory.createConicalTensileBayMesh(7.5, 6.5, 4.2);
        assertTrue(tensile.getPoints().size() > 0);

        Group towers = SicsMeshFactory.buildFloodlightTowers();
        assertEquals(4, towers.getChildren().size(), "SICS has exactly 4 corner floodlight towers");

        MeshView hill = SicsMeshFactory.createGreenGalleryHillockMesh();
        assertTrue(((TriangleMesh) hill.getMesh()).getPoints().size() > 100);
    }
}
