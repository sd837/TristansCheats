#include <jni.h>
#include <algorithm>
#include <cmath>
#include <limits>

namespace {

struct Vec2 {
    float x = 0.0f;
    float y = 0.0f;
};

Vec2 operator+(Vec2 a, Vec2 b) {
    return {a.x + b.x, a.y + b.y};
}

Vec2 operator-(Vec2 a, Vec2 b) {
    return {a.x - b.x, a.y - b.y};
}

Vec2 operator*(Vec2 a, float scale) {
    return {a.x * scale, a.y * scale};
}

float dot(Vec2 a, Vec2 b) {
    return a.x * b.x + a.y * b.y;
}

float lengthSquared(Vec2 value) {
    return dot(value, value);
}

float length(Vec2 value) {
    return std::sqrt(lengthSquared(value));
}

Vec2 normalized(Vec2 value, Vec2 fallback = {1.0f, 0.0f}) {
    const float size = length(value);

    if (size < 0.00001f) {
        return fallback;
    }

    return {value.x / size, value.y / size};
}

float clampValue(float value, float minimum, float maximum) {
    return std::max(minimum, std::min(value, maximum));
}

Vec2 previousAim{1.0f, 0.0f};
bool hasPreviousAim = false;
float dodgeCooldown = 0.0f;

}

extern "C"
JNIEXPORT jfloatArray JNICALL
Java_com_tristan_cheats_NativeEngine_tick(
    JNIEnv *env,
    jobject,
    jfloat deltaTime,
    jfloat playerX,
    jfloat playerY,
    jfloat facingX,
    jfloat facingY,
    jfloatArray targetArray,
    jfloatArray projectileArray,
    jfloatArray configArray
) {
    float output[8] = {
        0.0f, 0.0f, 0.0f, -1.0f,
        0.0f, 0.0f, 0.0f, 0.0f
    };

    const jsize targetLength = env->GetArrayLength(targetArray);
    const jsize projectileLength =
        env->GetArrayLength(projectileArray);
    const jsize configLength = env->GetArrayLength(configArray);

    if (
        targetLength % 7 != 0 ||
        projectileLength % 5 != 0 ||
        configLength < 10
    ) {
        jfloatArray result = env->NewFloatArray(8);
        env->SetFloatArrayRegion(result, 0, 8, output);
        return result;
    }

    jfloat *targets =
        env->GetFloatArrayElements(targetArray, nullptr);
    jfloat *projectiles =
        env->GetFloatArrayElements(projectileArray, nullptr);
    jfloat *config =
        env->GetFloatArrayElements(configArray, nullptr);

    const float dt = clampValue(deltaTime, 0.0f, 0.1f);
    const Vec2 player{playerX, playerY};
    const Vec2 facing = normalized({facingX, facingY});

    const bool aimEnabled = config[0] > 0.5f;
    const bool dodgeEnabled = config[1] > 0.5f;
    const float fov = clampValue(config[2], 1.0f, 360.0f);
    const float aimRange = std::max(0.01f, config[3]);
    const float smoothing = clampValue(config[4], 0.0f, 1.0f);
    const float projectileSpeed = std::max(0.01f, config[5]);
    const float dodgeDistance = std::max(0.01f, config[6]);
    const float dodgeHorizon = std::max(0.05f, config[7]);
    const float playerRadius = std::max(0.01f, config[8]);
    const float configuredCooldown = std::max(0.0f, config[9]);

    if (aimEnabled) {
        int bestTarget = -1;
        float bestScore = std::numeric_limits<float>::max();

        for (int index = 0; index < targetLength / 7; ++index) {
            const jfloat *target = targets + index * 7;

            const bool visible = target[5] > 0.5f;
            const bool enemy = target[6] > 0.5f;
            const float health = target[4];

            if (!visible || !enemy || health <= 0.0f) {
                continue;
            }

            const Vec2 targetPosition{target[0], target[1]};
            const Vec2 difference = targetPosition - player;
            const float distance = length(difference);

            if (distance > aimRange || distance < 0.0001f) {
                continue;
            }

            const Vec2 direction = normalized(difference);
            const float cosine =
                clampValue(dot(facing, direction), -1.0f, 1.0f);
            const float angle = std::acos(cosine);
            const float halfFov =
                fov * 0.5f * 3.1415926535f / 180.0f;

            if (angle > halfFov) {
                continue;
            }

            const float angleScore =
                halfFov > 0.0f ? angle / halfFov : 0.0f;
            const float distanceScore = distance / aimRange;
            const float healthScore =
                clampValue(health / 100.0f, 0.0f, 1.0f);

            const float score =
                angleScore * 0.65f +
                distanceScore * 0.25f +
                healthScore * 0.10f;

            if (score < bestScore) {
                bestScore = score;
                bestTarget = index;
            }
        }

        if (bestTarget >= 0) {
            const jfloat *target = targets + bestTarget * 7;
            const Vec2 targetPosition{target[0], target[1]};
            const Vec2 targetVelocity{target[2], target[3]};

            Vec2 predicted = targetPosition;

            for (int iteration = 0; iteration < 3; ++iteration) {
                const float distance = length(predicted - player);
                const float leadTime = distance / projectileSpeed;
                predicted =
                    targetPosition + targetVelocity * leadTime;
            }

            const Vec2 desired = normalized(predicted - player);

            if (!hasPreviousAim) {
                previousAim = desired;
                hasPreviousAim = true;
            }

            const float responsiveness =
                35.0f - smoothing * 30.0f;
            const float blend =
                1.0f - std::exp(-responsiveness * dt);

            previousAim = normalized(
                previousAim + (desired - previousAim) * blend,
                desired
            );

            output[0] = 1.0f;
            output[1] = previousAim.x;
            output[2] = previousAim.y;
            output[3] = static_cast<float>(bestTarget);
        } else {
            hasPreviousAim = false;
        }
    } else {
        hasPreviousAim = false;
    }

    dodgeCooldown = std::max(0.0f, dodgeCooldown - dt);

    if (dodgeEnabled && dodgeCooldown <= 0.0f) {
        int dangerousProjectile = -1;
        float earliestImpact = dodgeHorizon + 1.0f;
        float collisionRadius = playerRadius;

        for (
            int index = 0;
            index < projectileLength / 5;
            ++index
        ) {
            const jfloat *projectile =
                projectiles + index * 5;

            const Vec2 position{
                projectile[0],
                projectile[1]
            };
            const Vec2 velocity{
                projectile[2],
                projectile[3]
            };

            const float speedSquared = lengthSquared(velocity);

            if (speedSquared < 0.0001f) {
                continue;
            }

            const Vec2 relative = position - player;
            const float impactTime =
                -dot(relative, velocity) / speedSquared;

            if (
                impactTime < 0.0f ||
                impactTime > dodgeHorizon
            ) {
                continue;
            }

            const Vec2 closestPoint =
                relative + velocity * impactTime;

            const float combinedRadius =
                playerRadius +
                std::max(0.0f, projectile[4]) +
                0.15f;

            if (
                lengthSquared(closestPoint) <=
                    combinedRadius * combinedRadius &&
                impactTime < earliestImpact
            ) {
                dangerousProjectile = index;
                earliestImpact = impactTime;
                collisionRadius = combinedRadius;
            }
        }

        if (dangerousProjectile >= 0) {
            const jfloat *projectile =
                projectiles + dangerousProjectile * 5;

            const Vec2 position{
                projectile[0],
                projectile[1]
            };
            const Vec2 velocity{
                projectile[2],
                projectile[3]
            };

            const Vec2 direction = normalized(velocity);
            const Vec2 perpendicular{-direction.y, direction.x};
            const Vec2 futureProjectile =
                position + velocity * earliestImpact;

            Vec2 bestDirection = perpendicular;
            float bestClearance =
                -std::numeric_limits<float>::max();

            for (int side = 0; side < 2; ++side) {
                const Vec2 candidate =
                    side == 0
                    ? perpendicular
                    : perpendicular * -1.0f;

                const Vec2 destination =
                    player + candidate * dodgeDistance;

                const float clearance =
                    length(destination - futureProjectile) -
                    collisionRadius;

                if (clearance > bestClearance) {
                    bestClearance = clearance;
                    bestDirection = candidate;
                }
            }

            output[4] = 1.0f;
            output[5] = bestDirection.x;
            output[6] = bestDirection.y;
            output[7] = clampValue(
                1.0f - earliestImpact / dodgeHorizon,
                0.0f,
                1.0f
            );

            dodgeCooldown = configuredCooldown;
        }
    }

    env->ReleaseFloatArrayElements(
        targetArray,
        targets,
        JNI_ABORT
    );
    env->ReleaseFloatArrayElements(
        projectileArray,
        projectiles,
        JNI_ABORT
    );
    env->ReleaseFloatArrayElements(
        configArray,
        config,
        JNI_ABORT
    );

    jfloatArray result = env->NewFloatArray(8);
    env->SetFloatArrayRegion(result, 0, 8, output);
    return result;
}
