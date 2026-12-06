package com.sics.desktop.view;

import javafx.scene.Group;
import javafx.scene.image.Image;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SicsMeshFactoryTest {

    @Test
    void buildsOutfieldTextureAndArchitecturalSicsMeshesHeadlessly() {
        Image grassTex = SicsMeshFactory.createStripedOutfieldTexture(256, 256);
        assertEquals(256.0, grassTex.getWidth(), 0.1);
        assertEquals(256.0, grassTex.getHeight(), 0.1);

        Image bannerTex = SicsMeshFactory.createLedBannerTexture(512, 64, "SYLHET INTERNATIONAL CRICKET STADIUM • GRAND STAND ৳2,000 • CLUB HOUSE ৳500 • GREEN GALLERY ৳200");
        assertEquals(512.0, bannerTex.getWidth(), 0.1);

        Group architecture = SicsMeshFactory.buildStaticArchitectureGroup();
        assertNotNull(architecture);
        assertFalse(architecture.getChildren().isEmpty());

        TriangleMesh tensile = SicsMeshFactory.createConicalTensileBayMesh(7.5, 6.5, 4.2);
        assertTrue(tensile.getPoints().size() > 0);
        assertTrue(tensile.getFaces().size() > 0);

        Group towers = SicsMeshFactory.buildFloodlightTowers();
        assertEquals(4, towers.getChildren().size(), "SICS has exactly 4 corner floodlight towers");

        MeshView hill = SicsMeshFactory.createGreenGalleryHillockMesh();
        TriangleMesh hillMesh = (TriangleMesh) hill.getMesh();
        assertTrue(hillMesh.getPoints().size() > 100);
    }
}
