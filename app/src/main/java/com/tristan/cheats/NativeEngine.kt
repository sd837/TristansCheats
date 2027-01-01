package com.tristan.cheats

object NativeEngine {

    init {
        System.loadLibrary("tristan")
    }

    /*
     * Targets: x, y, velocityX, velocityY, health, visible, enemy.
     * Projectiles: x, y, velocityX, velocityY, radius.
     *
     * Output:
     * aimValid, aimX, aimY, targetIndex,
     * dodgeActive, dodgeX, dodgeY, urgency.
     */
    external fun tick(
        dt: Float,
        playerX: Float,
        playerY: Float,
        facingX: Float,
        facingY: Float,
        targets: FloatArray,
        projectiles: FloatArray,
        config: FloatArray
    ): FloatArray
}
