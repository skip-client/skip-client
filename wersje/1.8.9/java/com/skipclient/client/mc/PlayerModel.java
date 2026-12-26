package com.skipclient.client.mc;

import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.model.ModelPart;
import org.joml.Quaternionf;

/** Czesci postaci, do ktorych przyczepiaja sie kosmetyki. */
public final class PlayerModel {
    public final Part head, body, rightArm, leftArm, rightLeg, leftLeg;

    PlayerModel(PlayerEntityModel m) {
        head = new Part(m, m.head);
        body = new Part(m, m.body);
        rightArm = new Part(m, m.rightArm);
        leftArm = new Part(m, m.leftArm);
        rightLeg = new Part(m, m.rightLeg);
        leftLeg = new Part(m, m.leftLeg);
    }

    public record Part(PlayerEntityModel model, ModelPart raw) {
        public void translateAndRotate(PoseStack pose) {
            if (model.sneaking) pose.translate(0, 0.2, 0); // przy kucaniu gra opuszcza cala postac, a nie jej czesci
            pose.translate(raw.pivotX / 16, raw.pivotY / 16, raw.pivotZ / 16);
            if (raw.posX != 0 || raw.posY != 0 || raw.posZ != 0) pose.mulPose(new Quaternionf().rotationZYX(raw.posZ, raw.posY, raw.posX)); // posX/Y/Z to w tej wersji katy
        }
    }
}
