package de.texturemixer.cosmetic;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.util.Mth;

final class PikachuModel extends EntityModel<PikachuState> {
    private final ModelPart body, head, leftEar, rightEar, tail, leftEye, rightEye, leftGlint, rightGlint, armN, armP, footN, footP,
            hatXmas, hatGlasses, hatCrown, hatParty;
    PikachuModel() { this(create()); }
    private PikachuModel(ModelPart root) {
        super(root);
        body = root.getChild("body"); head = body.getChild("head");
        leftEar = head.getChild("left_ear"); rightEar = head.getChild("right_ear");
        tail = body.getChild("tail");
        armN = body.getChild("arm-1"); armP = body.getChild("arm1");
        leftEye = head.getChild("eye_l"); rightEye = head.getChild("eye_r");
        leftGlint = leftEye.getChild("glint"); rightGlint = rightEye.getChild("glint");
        footN = body.getChild("foot-1"); footP = body.getChild("foot1");
        hatXmas = head.getChild("hat_xmas"); hatGlasses = head.getChild("hat_glasses");
        hatCrown = head.getChild("hat_crown"); hatParty = head.getChild("hat_party");
    }
    private static CubeListBuilder box(int material, float x,float y,float z,float w,float h,float d) {
        return CubeListBuilder.create().texOffs(0, material * 32 + 1).addBox(x,y,z,w,h,d);
    }
    private static ModelPart create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", box(0,-3,-7,-2,6,7,4), PartPose.ZERO);
        body.addOrReplaceChild("belly",box(1,-2,-5.2f,-2.08f,4,4,0.2f),PartPose.ZERO);
        for (int sign : new int[]{-1,1}) {
            body.addOrReplaceChild("foot"+sign,box(0,-1.4f,-1,-2.7f,2.8f,1.5f,4),PartPose.offset(sign*2,0,0));
            body.addOrReplaceChild("arm"+sign,box(0,-0.7f,0,-0.8f,1.4f,3.3f,1.6f),
                PartPose.offsetAndRotation(sign*2.8f,-6,-1, -0.28f,0,sign*-0.16f));
        }
        PartDefinition head = body.addOrReplaceChild("head",box(0,-3.5f,-5,-3,7,5.5f,5.5f),PartPose.offset(0,-6.7f,-0.3f));
        for (int sign : new int[]{-1,1}) {
            String suffix = sign == -1 ? "r" : "l";
            PartDefinition eye = head.addOrReplaceChild("eye_"+suffix,box(2,-0.7f,-0.9f,-0.2f,1.4f,1.8f,0.35f),
                PartPose.offset(sign*1.75f,-2.8f,-3.13f));
            eye.addOrReplaceChild("glint",box(4,-0.35f,-0.65f,-0.24f,0.55f,0.55f,0.2f),PartPose.ZERO);
            head.addOrReplaceChild("cheek"+sign,box(3,-0.75f,-0.6f,-0.15f,1.5f,1.2f,0.25f),PartPose.offset(sign*2.6f,-1.0f,-3.13f));
            PartDefinition ear = head.addOrReplaceChild(sign == -1 ? "right_ear" : "left_ear",
                box(0,-.72f,-5.5f,-.48f,1.44f,5.5f,.96f),
                PartPose.offsetAndRotation(sign*2.1f,-4.5f,0, -0.08f,0,sign*0.26f));
            // Rounded capsule contour, retaining the original ear length and pivots.
            ear.addOrReplaceChild("soft_sides",box(0,-.9f,-4.85f,-.34f,1.8f,4.35f,.68f),PartPose.ZERO);
            ear.addOrReplaceChild("tip",box(2,-.76f,-6.3f,-.46f,1.52f,1.05f,.92f),PartPose.ZERO);
            ear.addOrReplaceChild("tip_round",box(2,-.64f,-6.85f,-.39f,1.28f,.60f,.78f),PartPose.ZERO);
            ear.addOrReplaceChild("tip_cap",box(2,-.44f,-7.26f,-.29f,.88f,.46f,.58f),PartPose.ZERO);
            ear.addOrReplaceChild("tip_end",box(2,-.22f,-7.5f,-.18f,.44f,.28f,.36f),PartPose.ZERO);
            ear.addOrReplaceChild("inside",box(1,-.38f,-4.8f,-.53f,.76f,4,.1f),PartPose.ZERO);
        }
        // Hüte und Brille: Material 6 Gold, 7 Rot, 8 Weiß, 9 Dunkel (feste Farben, siehe PikachuCosmetic)
        PartDefinition xmas = head.addOrReplaceChild("hat_xmas", CubeListBuilder.create(), PartPose.offsetAndRotation(0, -4.8f, -0.2f, 0.10f, 0, 0.10f));
        xmas.addOrReplaceChild("brim", box(8, -1.6f, -0.5f, -1.8f, 3.2f, 0.9f, 3.6f), PartPose.ZERO);
        xmas.addOrReplaceChild("c1", box(7, -1.2f, -1.5f, -1.4f, 2.4f, 1.0f, 2.8f), PartPose.ZERO);
        xmas.addOrReplaceChild("c2", box(7, -0.9f, -2.4f, -1.0f, 1.8f, 0.9f, 2.2f), PartPose.offsetAndRotation(0, 0, 0.1f, 0.12f, 0, 0));
        xmas.addOrReplaceChild("c3", box(7, -0.65f, -3.1f, -0.6f, 1.3f, 0.7f, 1.6f), PartPose.offsetAndRotation(0, 0, 0.25f, 0.28f, 0, 0));
        xmas.addOrReplaceChild("c4", box(7, -0.45f, -3.7f, -0.2f, 0.9f, 0.6f, 1.2f), PartPose.offsetAndRotation(0, 0, 0.5f, 0.55f, 0, 0));
        xmas.addOrReplaceChild("bobble", box(8, -0.5f, -3.5f, 0.9f, 1.0f, 1.0f, 1.0f), PartPose.offset(0, 0.4f, 0.7f));
        PartDefinition glasses = head.addOrReplaceChild("hat_glasses", CubeListBuilder.create(), PartPose.ZERO);
        for (int sign : new int[]{-1, 1}) {
            PartDefinition lens = glasses.addOrReplaceChild("lens" + sign, box(9, -1.15f, -1.0f, -0.6f, 2.3f, 1.8f, 0.5f), PartPose.offset(sign * 1.75f, -2.8f, -3.13f));
            lens.addOrReplaceChild("shine", box(8, -0.9f, -0.75f, -0.66f, 0.55f, 0.35f, 0.1f), PartPose.ZERO);
            glasses.addOrReplaceChild("temple" + sign, box(9, -0.2f, -0.2f, 0f, 0.4f, 0.4f, 3.0f), PartPose.offset(sign * 3.0f, -3.2f, -3.2f));
        }
        glasses.addOrReplaceChild("bridge", box(9, -0.8f, -0.25f, -0.6f, 1.6f, 0.4f, 0.4f), PartPose.offset(0, -3.4f, -3.13f));
        PartDefinition crown = head.addOrReplaceChild("hat_crown", CubeListBuilder.create(), PartPose.offset(0, -4.9f, -0.2f));
        crown.addOrReplaceChild("band", box(6, -1.6f, -0.8f, -1.6f, 3.2f, 1.0f, 3.2f), PartPose.ZERO);
        for (int sx : new int[]{-1, 1}) for (int sz : new int[]{-1, 1}) {
            crown.addOrReplaceChild("spike" + sx + sz, box(6, -0.35f, -1.8f, -0.35f, 0.7f, 1.1f, 0.7f), PartPose.offset(sx * 1.25f, 0, sz * 1.25f));
        }
        crown.addOrReplaceChild("spike_mid", box(6, -0.4f, -2.2f, -1.55f, 0.8f, 1.5f, 0.8f), PartPose.ZERO);
        crown.addOrReplaceChild("gem", box(7, -0.35f, -0.65f, -1.72f, 0.7f, 0.6f, 0.15f), PartPose.ZERO);
        PartDefinition party = head.addOrReplaceChild("hat_party", CubeListBuilder.create(), PartPose.offsetAndRotation(0, -4.8f, -0.2f, 0, 0, 0.12f));
        party.addOrReplaceChild("p1", box(7, -1.4f, -1.0f, -1.4f, 2.8f, 1.1f, 2.8f), PartPose.ZERO);
        party.addOrReplaceChild("p2", box(8, -1.05f, -1.9f, -1.05f, 2.1f, 0.9f, 2.1f), PartPose.ZERO);
        party.addOrReplaceChild("p3", box(7, -0.75f, -2.7f, -0.75f, 1.5f, 0.8f, 1.5f), PartPose.ZERO);
        party.addOrReplaceChild("p4", box(8, -0.45f, -3.4f, -0.45f, 0.9f, 0.7f, 0.9f), PartPose.ZERO);
        party.addOrReplaceChild("pom", box(6, -0.45f, -4.0f, -0.45f, 0.9f, 0.6f, 0.9f), PartPose.ZERO);
        head.addOrReplaceChild("nose",box(2,-0.3f,-0.3f,-0.3f,0.6f,0.4f,0.4f),PartPose.offset(0,-1.5f,-3.1f));
        head.addOrReplaceChild("mouth",box(2,-0.55f,0,-0.1f,1.1f,0.18f,0.18f),PartPose.offset(0,-0.65f,-3.1f));
        body.addOrReplaceChild("tail",box(5,-.4f,-1.4f,-.35f,.8f,1.4f,.7f),PartPose.offset(0,-2,3));
        return PikachuTail.install(LayerDefinition.create(mesh,64,320).bakeRoot());
    }
    @Override public void setupAnim(PikachuState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        body.y = Mth.sin(t*0.09f)*0.10f;
        body.zRot = Mth.sin(t*0.045f)*0.015f;
        head.yRot = Mth.sin(t*0.025f)*0.14f;
        head.xRot = Mth.sin(t*0.038f)*0.055f;
        head.zRot = Mth.sin(t*0.019f)*0.07f;
        float cycle = t % 170;
        float twitch = cycle > 135 && cycle < 155 ? Mth.sin((cycle-135)*Mth.PI/10)*0.11f : 0;
        leftEar.zRot += twitch; rightEar.xRot += twitch*0.65f;
        tail.yRot = Mth.sin(t*0.08f)*0.14f; tail.xScale=state.left?1:-1; tail.x=state.left?1.8f:-1.8f;
        float blinkPhase = t % 97;
        float openness = blinkPhase < 5 ? Math.max(0.07f,Math.abs(blinkPhase-2.5f)/2.5f) : 1;
        leftEye.yScale = rightEye.yScale = openness;
        leftGlint.visible = rightGlint.visible = openness > 0.5f;

        // Hüte und Brille
        hatXmas.visible = state.hat == 1;
        hatGlasses.visible = state.hat == 2;
        hatCrown.visible = state.hat == 3;
        hatParty.visible = state.hat == 4;
        hatXmas.xRot = 0.10f + Mth.sin(t * 0.07f) * 0.04f; // der Bommel wippt leicht

        // Laufen: Pikachu läuft auf der Schulter mit, die Füße wechseln sich ab
        if (state.walk > 0.02f) {
            float w = Math.min(1f, state.walk), p = state.walkPhase;
            float sn = Mth.sin(p);
            body.y += -Math.abs(Mth.sin(p)) * 0.55f * w;
            body.zRot += Mth.sin(p) * 0.06f * w;
            footN.xRot = sn * 0.95f * w;
            footP.xRot = -sn * 0.95f * w;
            armN.xRot += -sn * 0.8f * w;
            armP.xRot += sn * 0.8f * w;
            head.xRot += Mth.sin(p * 2f) * 0.05f * w;
            tail.yRot += Mth.sin(p) * 0.4f * w;
            leftEar.xRot += Mth.sin(p * 2f - 0.8f) * 0.14f * w;
            rightEar.xRot += Mth.sin(p * 2f - 0.8f) * 0.14f * w;
        } else {
            footN.xRot = 0f;
            footP.xRot = 0f;
        }

        // Bewegungsarten
        switch (state.anim) {
            case 1 -> { // Winken
                armP.xRot = -2.5f + Mth.sin(t * 0.45f) * 0.35f;
                armP.zRot += 0.5f;
                head.zRot += 0.12f;
            }
            case 2 -> { // Schlafen
                leftEye.yScale = rightEye.yScale = 0.07f;
                leftGlint.visible = rightGlint.visible = false;
                head.xRot = 0.42f + Mth.sin(t * 0.04f) * 0.03f;
                head.yRot = 0f;
                body.y = Mth.sin(t * 0.06f) * 0.18f;
                leftEar.zRot += 0.25f; rightEar.zRot -= 0.25f;
            }
            case 3 -> { // Tanzen
                float d = t * 0.35f;
                body.y = -Math.abs(Mth.sin(d)) * 0.9f;
                body.zRot = Mth.sin(d) * 0.16f;
                head.zRot = -Mth.sin(d) * 0.18f;
                armN.xRot = -0.28f + Mth.sin(d) * 1.1f;
                armP.xRot = -0.28f - Mth.sin(d) * 1.1f;
                tail.yRot = Mth.sin(d * 2f) * 0.35f;
                body.yRot = Mth.sin(d * 0.5f) * 0.55f; // dreht sich beim Tanzen hin und her
                leftEar.zRot += Mth.sin(d) * 0.22f;
                rightEar.zRot += Mth.sin(d) * 0.22f;
                footN.xRot = Mth.sin(d) * 0.7f;
                footP.xRot = -Mth.sin(d) * 0.7f;
            }
            default -> { }
        }
        if (state.cheer > 0f) { // freut sich: hüpft und reißt die Arme hoch
            float c = state.cheer;
            body.y -= Math.abs(Mth.sin((1f - c) * Mth.PI * 4f)) * 1.3f * c;
            armN.xRot = -2.4f * c + armN.xRot * (1f - c);
            armP.xRot = -2.4f * c + armP.xRot * (1f - c);
            leftEar.zRot += 0.2f * c; rightEar.zRot -= 0.2f * c;
            leftEye.yScale = rightEye.yScale = 1f;
        }
        if (state.scare > 0f) { // erschrickt nach einem Treffer: springt, Ohren hoch, Augen weit
            float c = state.scare;
            body.y -= Mth.sin(Math.min(1f, (1f - c) * 6f) * Mth.PI) * 1.8f * c;
            leftEar.zRot -= 0.35f * c;
            rightEar.zRot += 0.35f * c;
            leftEye.yScale = rightEye.yScale = 1f + 0.45f * c;
            leftGlint.visible = rightGlint.visible = true;
            armN.xRot = armN.xRot * (1f - c) + -1.7f * c;
            armP.xRot = armP.xRot * (1f - c) + -1.7f * c;
            head.zRot += Mth.sin(t * 2.4f) * 0.12f * c; // zittert
        }
    }
}





