package com.example.friendsfight.engine3d

import kotlin.math.*

/**
 * Procedural builder for high-detail 3D human anatomy, hairstyles, accessories,
 * vehicles, and architectural props with smooth normals and calibrated UVs.
 */
object MeshPrimitives {

    private class MeshBuilder {
        private val verts = ArrayList<Float>(1024)
        private val inds = ArrayList<Short>(2048)

        fun addVertex(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, u: Float, v: Float): Int {
            val idx = verts.size / 8
            val nLen = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.0001f)
            verts.add(x); verts.add(y); verts.add(z)
            verts.add(nx / nLen); verts.add(ny / nLen); verts.add(nz / nLen)
            verts.add(u); verts.add(v)
            return idx
        }

        fun addTriangle(a: Int, b: Int, c: Int) {
            inds.add(a.toShort())
            inds.add(b.toShort())
            inds.add(c.toShort())
        }

        fun addQuad(a: Int, b: Int, c: Int, d: Int) {
            addTriangle(a, b, c)
            addTriangle(a, c, d)
        }

        fun addBox(cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float) {
            val hx = sx * 0.5f; val hy = sy * 0.5f; val hz = sz * 0.5f
            // Front (+Z)
            val f0 = addVertex(cx - hx, cy - hy, cz + hz, 0f, 0f, 1f, 0f, 1f)
            val f1 = addVertex(cx + hx, cy - hy, cz + hz, 0f, 0f, 1f, 1f, 1f)
            val f2 = addVertex(cx + hx, cy + hy, cz + hz, 0f, 0f, 1f, 1f, 0f)
            val f3 = addVertex(cx - hx, cy + hy, cz + hz, 0f, 0f, 1f, 0f, 0f)
            addQuad(f0, f1, f2, f3)
            // Back (-Z)
            val b0 = addVertex(cx + hx, cy - hy, cz - hz, 0f, 0f, -1f, 0f, 1f)
            val b1 = addVertex(cx - hx, cy - hy, cz - hz, 0f, 0f, -1f, 1f, 1f)
            val b2 = addVertex(cx - hx, cy + hy, cz - hz, 0f, 0f, -1f, 1f, 0f)
            val b3 = addVertex(cx + hx, cy + hy, cz - hz, 0f, 0f, -1f, 0f, 0f)
            addQuad(b0, b1, b2, b3)
            // Right (+X)
            val r0 = addVertex(cx + hx, cy - hy, cz + hz, 1f, 0f, 0f, 0f, 1f)
            val r1 = addVertex(cx + hx, cy - hy, cz - hz, 1f, 0f, 0f, 1f, 1f)
            val r2 = addVertex(cx + hx, cy + hy, cz - hz, 1f, 0f, 0f, 1f, 0f)
            val r3 = addVertex(cx + hx, cy + hy, cz + hz, 1f, 0f, 0f, 0f, 0f)
            addQuad(r0, r1, r2, r3)
            // Left (-X)
            val l0 = addVertex(cx - hx, cy - hy, cz - hz, -1f, 0f, 0f, 0f, 1f)
            val l1 = addVertex(cx - hx, cy - hy, cz + hz, -1f, 0f, 0f, 1f, 1f)
            val l2 = addVertex(cx - hx, cy + hy, cz + hz, -1f, 0f, 0f, 1f, 0f)
            val l3 = addVertex(cx - hx, cy + hy, cz - hz, -1f, 0f, 0f, 0f, 0f)
            addQuad(l0, l1, l2, l3)
            // Top (+Y)
            val t0 = addVertex(cx - hx, cy + hy, cz + hz, 0f, 1f, 0f, 0f, 1f)
            val t1 = addVertex(cx + hx, cy + hy, cz + hz, 0f, 1f, 0f, 1f, 1f)
            val t2 = addVertex(cx + hx, cy + hy, cz - hz, 0f, 1f, 0f, 1f, 0f)
            val t3 = addVertex(cx - hx, cy + hy, cz - hz, 0f, 1f, 0f, 0f, 0f)
            addQuad(t0, t1, t2, t3)
            // Bottom (-Y)
            val d0 = addVertex(cx - hx, cy - hy, cz - hz, 0f, -1f, 0f, 0f, 1f)
            val d1 = addVertex(cx + hx, cy - hy, cz - hz, 0f, -1f, 0f, 1f, 1f)
            val d2 = addVertex(cx + hx, cy - hy, cz + hz, 0f, -1f, 0f, 1f, 0f)
            val d3 = addVertex(cx - hx, cy - hy, cz + hz, 0f, -1f, 0f, 0f, 0f)
            addQuad(d0, d1, d2, d3)
        }

        fun addEllipsoid(
            cx: Float, cy: Float, cz: Float,
            rx: Float, ry: Float, rz: Float,
            stacks: Int = 12, slices: Int = 16
        ) {
            val base = verts.size / 8
            for (i in 0..stacks) {
                val phi = PI * i / stacks
                val sinPhi = sin(phi).toFloat()
                val cosPhi = cos(phi).toFloat()
                for (j in 0..slices) {
                    val theta = 2.0 * PI * j / slices
                    val nx = sinPhi * sin(theta).toFloat()
                    val ny = cosPhi
                    val nz = sinPhi * cos(theta).toFloat()
                    addVertex(
                        cx + rx * nx,
                        cy + ry * ny,
                        cz + rz * nz,
                        nx / rx, ny / ry, nz / rz,
                        j.toFloat() / slices,
                        i.toFloat() / stacks
                    )
                }
            }
            val row = slices + 1
            for (i in 0 until stacks) {
                for (j in 0 until slices) {
                    val a = base + i * row + j
                    val b = a + row
                    addQuad(a, b, b + 1, a + 1)
                }
            }
        }

        fun addCylinder(
            cx: Float, cyBottom: Float, cz: Float,
            rBottom: Float, rTop: Float, height: Float,
            slices: Int = 16, axisZ: Boolean = false
        ) {
            val base = verts.size / 8
            for (ring in 0..1) {
                val y = if (ring == 0) 0f else height
                val r = if (ring == 0) rBottom else rTop
                for (j in 0..slices) {
                    val a = 2.0 * PI * j / slices
                    val ca = cos(a).toFloat()
                    val sa = sin(a).toFloat()
                    if (axisZ) {
                        addVertex(cx + r * ca, cyBottom + r * sa, cz + y - height * 0.5f, ca, sa, 0f, j.toFloat() / slices, ring.toFloat())
                    } else {
                        addVertex(cx + r * ca, cyBottom + y, cz + r * sa, ca, 0f, sa, j.toFloat() / slices, ring.toFloat())
                    }
                }
            }
            val row = slices + 1
            for (j in 0 until slices) {
                val a = base + j
                val b = base + row + j
                addQuad(a, a + 1, b + 1, b)
            }
            // Caps
            val botCenter = addVertex(
                cx, if (axisZ) cyBottom else cyBottom, if (axisZ) cz - height * 0.5f else cz,
                0f, if (axisZ) 0f else -1f, if (axisZ) -1f else 0f, 0.5f, 0.5f
            )
            for (j in 0 until slices) {
                val p0 = base + j
                val p1 = base + j + 1
                addTriangle(botCenter, p1, p0)
            }
            val topCenter = addVertex(
                cx, if (axisZ) cyBottom else cyBottom + height, if (axisZ) cz + height * 0.5f else cz,
                0f, if (axisZ) 0f else 1f, if (axisZ) 1f else 0f, 0.5f, 0.5f
            )
            for (j in 0 until slices) {
                val p0 = base + row + j
                val p1 = base + row + j + 1
                addTriangle(topCenter, p0, p1)
            }
        }

        fun build(): Mesh3D = Mesh3D(verts.toFloatArray(), inds.toShortArray())
    }

    /**
     * Builds an anatomically sculpted 3D human head with brow ridge, eye sockets,
     * cheekbones, nasal bridge & tip, lips, chin, jawline, and 3D ears.
     * Calibrated frontal UV mapping maps `fardin_face_uv.png` / `riya_face_uv.png` cleanly.
     */
    fun createSculptedHead(isFemale: Boolean): Mesh3D {
        val stacks = 30
        val slices = 32
        val verts = ArrayList<Float>((stacks + 1) * (slices + 1) * 8)
        val inds = ArrayList<Short>(stacks * slices * 6)

        val rx = if (isFemale) 0.096f else 0.102f
        val ry = if (isFemale) 0.122f else 0.128f
        val rz = if (isFemale) 0.108f else 0.114f

        val positions = Array((stacks + 1) * (slices + 1)) { FloatArray(3) }
        val uvs = Array((stacks + 1) * (slices + 1)) { FloatArray(2) }

        for (i in 0..stacks) {
            val phi = PI * i / stacks
            val sinPhi = sin(phi).toFloat()
            val cosPhi = cos(phi).toFloat() // +1 top of skull, -1 bottom chin
            for (j in 0..slices) {
                val theta = (2.0 * PI * j / slices) - PI // 0 is +Z (face front)
                val ux = sinPhi * sin(theta).toFloat()
                val uy = cosPhi
                val uz = sinPhi * cos(theta).toFloat()

                var x = ux * rx
                var y = uy * ry
                var z = uz * rz

                // Skull back elongation
                if (uz < 0f) {
                    z *= 1.08f
                }
                // Jaw & chin taper below cheeks
                if (uy < -0.15f) {
                    val jawT = ((-uy - 0.15f) / 0.85f).coerceIn(0f, 1f)
                    val taper = if (isFemale) 1f - jawT * 0.42f else 1f - jawT * 0.30f
                    x *= taper
                    if (uz > 0.25f) {
                        z += jawT * 0.012f * (1f - jawT)
                    }
                }
                // Cheekbone, brow, nasal alae & jaw sculpt on front hemisphere
                if (uz > 0.15f) {
                    val frontness = ((uz - 0.15f) / 0.85f).coerceIn(0f, 1f)
                    val centerWeight = exp(-(ux * ux) * 14f)
                    // Prominent natural brow ridge
                    val brow = exp(-((uy - 0.17f) * (uy - 0.17f)) * 88f) * exp(-(ux * ux) * 4.5f)
                    z += brow * 0.010f * frontness
                    // Subtle cheekbone fullness
                    val cheekY = exp(-((uy + 0.08f) * (uy + 0.08f)) * 55f)
                    val cheekX = exp(-((abs(ux) - 0.56f) * (abs(ux) - 0.56f)) * 28f)
                    z += cheekY * cheekX * 0.009f * frontness
                    x += sign(ux) * cheekY * cheekX * 0.004f * frontness
                    // Subtle eye socket recess
                    val eyeY = exp(-((uy - 0.03f) * (uy - 0.03f)) * 120f)
                    val eyeX = exp(-((abs(ux) - 0.34f) * (abs(ux) - 0.34f)) * 60f)
                    z -= eyeY * eyeX * 0.011f
                    // Sculpted 3D nasal bridge, tip, and nostril wings (alae)
                    val noseY = exp(-((uy + 0.10f) * (uy + 0.10f)) * 42f)
                    val noseTip = exp(-((uy + 0.18f) * (uy + 0.18f)) * 110f)
                    val noseWings = exp(-((uy + 0.21f) * (uy + 0.21f)) * 150f) *
                        exp(-((abs(ux) - 0.14f) * (abs(ux) - 0.14f)) * 90f)
                    z += (noseY * 0.019f + noseTip * 0.016f) * centerWeight * frontness + noseWings * 0.007f * frontness
                    // Philtrum & sculpted lips/chin prominence
                    val philtrum = exp(-((uy + 0.29f) * (uy + 0.29f)) * 160f) * exp(-(ux * ux) * 90f)
                    z -= philtrum * 0.003f * frontness
                    val lips = exp(-((uy + 0.38f) * (uy + 0.38f)) * 120f) * exp(-(ux * ux) * 16f)
                    z += lips * 0.011f * frontness
                    val chin = exp(-((uy + 0.65f) * (uy + 0.65f)) * 75f) * centerWeight
                    z += chin * 0.011f * frontness
                }

                val idx = i * (slices + 1) + j
                positions[idx][0] = x
                positions[idx][1] = y + ry * 0.92f // Origin at neck base
                positions[idx][2] = z

                // Calibrated frontal planar UV for photo-projected face textures
                if (uz > 0.12f) {
                    val u = (0.5f + (x / (rx * 1.10f)) * 0.33f).coerceIn(0.06f, 0.94f)
                    val v = (0.50f - (y / (ry * 1.05f)) * 0.40f).coerceIn(0.06f, 0.94f)
                    uvs[idx][0] = u
                    uvs[idx][1] = v
                } else {
                    // Pure skin tone corner sample on back/sides of skull
                    uvs[idx][0] = 0.05f
                    uvs[idx][1] = 0.50f
                }
            }
        }

        // Compute smooth vertex normals from deformed surface
        val normals = Array(positions.size) { FloatArray(3) }
        val row = slices + 1
        for (i in 0 until stacks) {
            for (j in 0 until slices) {
                val a = i * row + j
                val b = a + row
                val c = b + 1
                val d = a + 1
                inds.add(a.toShort()); inds.add(b.toShort()); inds.add(c.toShort())
                inds.add(a.toShort()); inds.add(c.toShort()); inds.add(d.toShort())

                accumulateNormal(positions, normals, a, b, c)
                accumulateNormal(positions, normals, a, c, d)
            }
        }

        for (k in positions.indices) {
            val p = positions[k]
            val n = normals[k]
            val nLen = sqrt(n[0] * n[0] + n[1] * n[1] + n[2] * n[2]).coerceAtLeast(0.0001f)
            verts.add(p[0]); verts.add(p[1]); verts.add(p[2])
            verts.add(n[0] / nLen); verts.add(n[1] / nLen); verts.add(n[2] / nLen)
            verts.add(uvs[k][0]); verts.add(uvs[k][1])
        }

        // Build sculpted head + 3D ears (mapped to pure skin corner UV 0.05, 0.50)
        val headMesh = MeshBuilder()
        for (k in positions.indices) {
            val p = positions[k]
            val n = normals[k]
            headMesh.addVertex(p[0], p[1], p[2], n[0], n[1], n[2], uvs[k][0], uvs[k][1])
        }
        for (i in 0 until stacks) {
            for (j in 0 until slices) {
                val a = i * row + j
                val b = a + row
                headMesh.addQuad(a, b, b + 1, a + 1)
            }
        }
        addEarVertices(headMesh, -rx * 0.96f, ry * 0.90f, -0.005f, 0.015f, 0.028f, 0.020f)
        addEarVertices(headMesh, rx * 0.96f, ry * 0.90f, -0.005f, 0.015f, 0.028f, 0.020f)
        return headMesh.build()
    }

    private fun addEarVertices(
        b: MeshBuilder,
        cx: Float, cy: Float, cz: Float,
        rx: Float, ry: Float, rz: Float
    ) {
        val stacks = 6
        val slices = 8
        val grid = Array(stacks + 1) { IntArray(slices + 1) }
        for (i in 0..stacks) {
            val phi = PI * i / stacks
            val sinPhi = sin(phi).toFloat()
            val cosPhi = cos(phi).toFloat()
            for (j in 0..slices) {
                val theta = 2.0 * PI * j / slices
                val nx = sinPhi * sin(theta).toFloat()
                val ny = cosPhi
                val nz = sinPhi * cos(theta).toFloat()
                grid[i][j] = b.addVertex(
                    cx + rx * nx, cy + ry * ny, cz + rz * nz,
                    nx / rx, ny / ry, nz / rz,
                    0.05f, 0.50f
                )
            }
        }
        for (i in 0 until stacks) {
            for (j in 0 until slices) {
                b.addQuad(grid[i][j], grid[i + 1][j], grid[i + 1][j + 1], grid[i][j + 1])
            }
        }
    }

    private fun accumulateNormal(pos: Array<FloatArray>, norm: Array<FloatArray>, ia: Int, ib: Int, ic: Int) {
        val a = pos[ia]; val b = pos[ib]; val c = pos[ic]
        val ux = b[0] - a[0]; val uy = b[1] - a[1]; val uz = b[2] - a[2]
        val vx = c[0] - a[0]; val vy = c[1] - a[1]; val vz = c[2] - a[2]
        val nx = uy * vz - uz * vy
        val ny = uz * vx - ux * vz
        val nz = ux * vy - uy * vx
        for (idx in intArrayOf(ia, ib, ic)) {
            norm[idx][0] += nx; norm[idx][1] += ny; norm[idx][2] += nz
        }
    }

    /**
     * Smooth tapered 3D organic limb segment extending downward from origin (0,0,0) to (0,-length,0),
     * or upward if `upward = true`.
     */
    fun createTaperedLimb(
        topRadiusX: Float, topRadiusZ: Float,
        midRadiusX: Float, midRadiusZ: Float,
        bottomRadiusX: Float, bottomRadiusZ: Float,
        length: Float,
        upward: Boolean = false,
        slices: Int = 18,
        rings: Int = 8
    ): Mesh3D {
        val b = MeshBuilder()
        val dir = if (upward) 1f else -1f
        for (r in 0..rings) {
            val t = r.toFloat() / rings
            val y = dir * t * length
            // Muscle bulge profile (quadratic blend through midRadius)
            val wTop = (1f - t) * (1f - t)
            val wMid = 2f * t * (1f - t)
            val wBot = t * t
            val rx = topRadiusX * wTop + midRadiusX * wMid + bottomRadiusX * wBot
            val rz = topRadiusZ * wTop + midRadiusZ * wMid + bottomRadiusZ * wBot
            for (j in 0..slices) {
                val a = 2.0 * PI * j / slices
                val ca = cos(a).toFloat()
                val sa = sin(a).toFloat()
                b.addVertex(rx * ca, y, rz * sa, ca / rx, 0f, sa / rz, j.toFloat() / slices, t)
            }
        }
        val row = slices + 1
        for (r in 0 until rings) {
            for (j in 0 until slices) {
                val a = r * row + j
                val c = a + row
                if (upward) {
                    b.addQuad(a, a + 1, c + 1, c)
                } else {
                    b.addQuad(a, c, c + 1, a + 1)
                }
            }
        }
        // Rounded shoulder/hip/joint caps
        b.addEllipsoid(0f, 0f, 0f, topRadiusX * 0.96f, topRadiusX * 0.85f, topRadiusZ * 0.96f, 6, 10)
        b.addEllipsoid(0f, dir * length, 0f, bottomRadiusX * 0.95f, bottomRadiusX * 0.8f, bottomRadiusZ * 0.95f, 6, 10)
        return b.build()
    }

    /**
     * Sculpted human torso (pelvis -> waist -> chest -> shoulders) with natural V-taper (male) or hourglass/jacket drape.
     * Origin at pelvis center (y=0), extending upward to shoulder line (y=height).
     */
    fun createSculptedTorso(isFemale: Boolean, isLooseTrousers: Boolean = false, height: Float = 0.52f): Mesh3D {
        val b = MeshBuilder()
        val rings = 8
        val slices = 18
        for (r in 0..rings) {
            val t = r.toFloat() / rings
            val y = t * height
            val rx = when {
                isFemale -> when {
                    t < 0.25f -> 0.145f - t * 0.08f
                    t < 0.55f -> 0.125f + (t - 0.25f) * 0.09f
                    t < 0.85f -> 0.152f + (t - 0.55f) * 0.10f
                    else -> 0.182f - (t - 0.85f) * 0.45f
                }
                else -> when {
                    t < 0.25f -> 0.145f - t * 0.04f
                    t < 0.78f -> 0.135f + (t - 0.25f) * 0.14f
                    else -> 0.210f - (t - 0.78f) * 0.48f
                }
            }
            val rz = when {
                t < 0.20f -> 0.108f
                t < 0.65f -> 0.102f + (t - 0.20f) * 0.055f
                t < 0.85f -> 0.126f
                else -> 0.126f - (t - 0.85f) * 0.35f
            }
            for (j in 0..slices) {
                val a = (2.0 * PI * j / slices) - PI // 0 = front (+Z)
                val sa = sin(a).toFloat()
                val ca = cos(a).toFloat()
                // Map front torso cleanly to u = 0..1, v = 1..0
                val u = (j.toFloat() / slices)
                val v = 1f - t
                b.addVertex(rx * sa, y, rz * ca, sa / rx, 0f, ca / rz, u, v)
            }
        }
        val row = slices + 1
        for (r in 0 until rings) {
            for (j in 0 until slices) {
                val a = r * row + j
                val c = a + row
                b.addQuad(a, a + 1, c + 1, c)
            }
        }
        b.addEllipsoid(0f, 0.02f, 0f, 0.142f, 0.06f, if (isLooseTrousers) 0.116f else 0.106f, 6, 12)
        return b.build()
    }

    fun createJacketCollar(): Mesh3D {
        val b = MeshBuilder()
        // Standing track-jacket collar around neck
        val slices = 16
        val rIn = 0.065f
        val rOut = 0.082f
        val h = 0.065f
        for (ring in 0..1) {
            val y = ring * h
            for (j in 0..slices) {
                // Leave small V-gap in front
                val a = 0.22 + (2.0 * PI - 0.44) * (j.toFloat() / slices)
                val sa = sin(a).toFloat()
                val ca = cos(a).toFloat()
                b.addVertex(rOut * sa, y, rOut * ca, sa, 0.2f, ca, j.toFloat() / slices, ring.toFloat())
            }
        }
        val row = slices + 1
        for (j in 0 until slices) {
            b.addQuad(j, j + 1, row + j + 1, row + j)
        }
        return b.build()
    }

    fun createHand(): Mesh3D {
        val b = MeshBuilder()
        // Sculpted palm base & back-of-hand taper
        b.addEllipsoid(0f, -0.034f, 0.006f, 0.036f, 0.038f, 0.022f, 8, 12)
        // Subtle knuckle ridge bar
        b.addEllipsoid(0f, -0.068f, 0.012f, 0.035f, 0.012f, 0.016f, 6, 10)
        // Four articulated curled fingers (index -> pinky) with realistic length stepping
        val fingerX = floatArrayOf(0.024f, 0.008f, -0.008f, -0.023f)
        val fingerLen = floatArrayOf(0.026f, 0.030f, 0.027f, 0.021f)
        val fingerR = floatArrayOf(0.0085f, 0.0088f, 0.0084f, 0.0072f)
        for (i in 0..3) {
            // Proximal segment
            b.addEllipsoid(fingerX[i], -0.082f, 0.018f, fingerR[i], fingerLen[i] * 0.62f, fingerR[i] * 0.95f, 5, 8)
            // Curled distal fingertip forming natural athletic semi-fist grip
            b.addEllipsoid(fingerX[i], -0.094f + (0.030f - fingerLen[i]) * 0.5f, 0.026f, fingerR[i] * 0.90f, fingerLen[i] * 0.48f, fingerR[i] * 0.92f, 5, 8)
        }
        // Opposable thumb (metacarpal pad + angled distal segment)
        b.addEllipsoid(0.028f, -0.036f, 0.022f, 0.013f, 0.022f, 0.013f, 6, 8)
        b.addEllipsoid(0.024f, -0.056f, 0.031f, 0.010f, 0.017f, 0.010f, 5, 8)
        return b.build()
    }

    fun createFootwear(isSandal: Boolean): Mesh3D {
        val b = MeshBuilder()
        if (isSandal) {
            // Riya's white open-toe heeled sandals
            b.addBox(0f, -0.035f, 0.04f, 0.075f, 0.018f, 0.19f) // sole
            b.addBox(0f, -0.055f, -0.03f, 0.035f, 0.032f, 0.04f) // heel
            b.addBox(0f, -0.012f, 0.085f, 0.078f, 0.020f, 0.045f) // front white strap
            b.addBox(0f, 0.014f, -0.015f, 0.074f, 0.014f, 0.022f) // ankle strap
        } else {
            // Detailed 3D athletic sneaker with rubber outsole, sculpted midsole, collar, tongue & toe cap
            b.addBox(0f, -0.044f, 0.046f, 0.090f, 0.022f, 0.226f) // outsole
            b.addEllipsoid(0f, -0.030f, 0.046f, 0.048f, 0.014f, 0.114f, 6, 12) // contoured midsole
            b.addEllipsoid(0f, -0.010f, 0.046f, 0.044f, 0.035f, 0.104f, 8, 14) // upper
            b.addEllipsoid(0f, -0.018f, 0.128f, 0.041f, 0.024f, 0.048f, 6, 10) // toe bumper
            b.addEllipsoid(0f, 0.022f, -0.020f, 0.041f, 0.022f, 0.048f, 6, 10) // padded ankle collar
            b.addBox(0f, 0.022f, 0.036f, 0.048f, 0.032f, 0.022f) // tongue
        }
        return b.build()
    }

    fun createHairMesh(style: String): Mesh3D {
        val b = MeshBuilder()
        when (style) {
            "curly_textured" -> {
                // Fardin's thick naturally curly black hair with layered curl clusters (Image 1)
                b.addEllipsoid(0f, 0.160f, -0.015f, 0.114f, 0.100f, 0.122f, 10, 14)
                val tufts = arrayOf(
                    floatArrayOf(0.0f, 0.244f, 0.050f, 0.058f, 0.048f, 0.058f),
                    floatArrayOf(-0.056f, 0.230f, 0.034f, 0.054f, 0.044f, 0.052f),
                    floatArrayOf(0.056f, 0.230f, 0.034f, 0.054f, 0.044f, 0.052f),
                    floatArrayOf(0.028f, 0.258f, -0.006f, 0.056f, 0.048f, 0.056f),
                    floatArrayOf(-0.034f, 0.252f, -0.020f, 0.054f, 0.046f, 0.054f),
                    floatArrayOf(-0.070f, 0.198f, 0.058f, 0.042f, 0.036f, 0.042f), // front forehead curls
                    floatArrayOf(0.070f, 0.198f, 0.058f, 0.042f, 0.036f, 0.042f),
                    floatArrayOf(0.012f, 0.208f, 0.080f, 0.044f, 0.034f, 0.038f),
                    floatArrayOf(-0.028f, 0.214f, 0.074f, 0.036f, 0.032f, 0.036f),
                    floatArrayOf(0.044f, 0.218f, 0.068f, 0.036f, 0.030f, 0.034f),
                    floatArrayOf(-0.052f, 0.214f, -0.058f, 0.058f, 0.048f, 0.058f),
                    floatArrayOf(0.052f, 0.214f, -0.058f, 0.058f, 0.048f, 0.058f),
                    floatArrayOf(0f, 0.145f, -0.106f, 0.102f, 0.090f, 0.054f), // full curly nape
                    floatArrayOf(-0.040f, 0.175f, -0.112f, 0.048f, 0.046f, 0.040f),
                    floatArrayOf(0.040f, 0.175f, -0.112f, 0.048f, 0.046f, 0.040f),
                    floatArrayOf(-0.102f, 0.155f, -0.020f, 0.030f, 0.068f, 0.060f),
                    floatArrayOf(0.102f, 0.155f, -0.020f, 0.030f, 0.068f, 0.060f)
                )
                for (t in tufts) {
                    b.addEllipsoid(t[0], t[1], t[2], t[3], t[4], t[5], 7, 10)
                }
            }
            "ponytail_headband", "half_up" -> {
                // Riya's sleek half-up dark hair flowing to shoulders (Image 2)
                b.addEllipsoid(0f, 0.158f, -0.018f, 0.104f, 0.092f, 0.112f, 10, 14)
                // Back curtain flowing down to shoulder blades
                b.addEllipsoid(0f, 0.035f, -0.088f, 0.102f, 0.125f, 0.046f, 10, 14)
                // Left and right shoulder-length waves framing neck
                b.addEllipsoid(-0.088f, 0.035f, -0.035f, 0.034f, 0.115f, 0.048f, 8, 10)
                b.addEllipsoid(0.088f, 0.035f, -0.035f, 0.034f, 0.115f, 0.048f, 8, 10)
                // Half-up crown volume
                b.addEllipsoid(0f, 0.215f, -0.045f, 0.072f, 0.045f, 0.068f, 8, 10)
            }
            "ponytail" -> {
                b.addEllipsoid(0f, 0.155f, -0.015f, 0.104f, 0.090f, 0.112f, 10, 14)
                b.addEllipsoid(0f, 0.135f, -0.135f, 0.045f, 0.095f, 0.048f, 8, 10)
                b.addEllipsoid(0f, 0.040f, -0.145f, 0.036f, 0.080f, 0.038f, 8, 10)
            }
            "spiky" -> {
                b.addEllipsoid(0f, 0.155f, -0.015f, 0.105f, 0.088f, 0.114f, 8, 12)
                for (k in -2..2) {
                    b.addCylinder(k * 0.034f, 0.20f, 0.01f, 0.028f, 0.004f, 0.085f, 8)
                    b.addCylinder(k * 0.030f, 0.19f, -0.045f, 0.026f, 0.004f, 0.075f, 8)
                }
            }
            "long", "bob" -> {
                b.addEllipsoid(0f, 0.155f, -0.015f, 0.105f, 0.092f, 0.115f, 10, 14)
                b.addEllipsoid(0f, 0.055f, -0.085f, 0.105f, 0.105f, 0.045f, 8, 12)
                b.addEllipsoid(-0.092f, 0.065f, -0.02f, 0.028f, 0.090f, 0.052f, 8, 10)
                b.addEllipsoid(0.092f, 0.065f, -0.02f, 0.028f, 0.090f, 0.052f, 8, 10)
            }
            "curly" -> {
                b.addEllipsoid(0f, 0.165f, -0.020f, 0.118f, 0.100f, 0.122f, 10, 14)
                b.addEllipsoid(-0.100f, 0.090f, -0.03f, 0.045f, 0.085f, 0.060f, 8, 10)
                b.addEllipsoid(0.100f, 0.090f, -0.03f, 0.045f, 0.085f, 0.060f, 8, 10)
            }
            "braids" -> {
                b.addEllipsoid(0f, 0.155f, -0.015f, 0.104f, 0.090f, 0.114f, 10, 14)
                b.addCylinder(-0.095f, -0.02f, -0.03f, 0.022f, 0.016f, 0.17f, 8)
                b.addCylinder(0.095f, -0.02f, -0.03f, 0.022f, 0.016f, 0.17f, 8)
            }
            "undercut", "fade" -> {
                b.addEllipsoid(0f, 0.170f, -0.012f, 0.096f, 0.072f, 0.110f, 8, 12)
                b.addEllipsoid(0f, 0.210f, 0.025f, 0.072f, 0.036f, 0.075f, 8, 10)
            }
            "topknot" -> {
                b.addEllipsoid(0f, 0.160f, -0.014f, 0.098f, 0.078f, 0.110f, 8, 12)
                b.addEllipsoid(0f, 0.242f, -0.048f, 0.044f, 0.046f, 0.044f, 8, 10)
            }
            else -> { // buzz / short
                b.addEllipsoid(0f, 0.155f, -0.012f, 0.102f, 0.082f, 0.112f, 8, 12)
            }
        }
        return b.build()
    }

    fun createSunglasses(): Mesh3D {
        val b = MeshBuilder()
        // Left & right frames/lenses + bridge + temple arms
        b.addBox(-0.036f, 0.132f, 0.112f, 0.044f, 0.030f, 0.010f)
        b.addBox(0.036f, 0.132f, 0.112f, 0.044f, 0.030f, 0.010f)
        b.addBox(0f, 0.140f, 0.114f, 0.032f, 0.008f, 0.010f)
        b.addBox(-0.088f, 0.138f, 0.055f, 0.008f, 0.008f, 0.115f)
        b.addBox(0.088f, 0.138f, 0.055f, 0.008f, 0.008f, 0.115f)
        return b.build()
    }

    fun createWatch(): Mesh3D {
        val b = MeshBuilder()
        b.addBox(0f, 0f, 0.042f, 0.032f, 0.036f, 0.014f)
        b.addCylinder(0f, -0.012f, 0f, 0.046f, 0.046f, 0.024f, 12)
        return b.build()
    }

    fun createUnitCube(): Mesh3D {
        val b = MeshBuilder()
        b.addBox(0f, 0f, 0f, 1f, 1f, 1f)
        return b.build()
    }

    fun createUnitSphere(stacks: Int = 16, slices: Int = 22): Mesh3D {
        val b = MeshBuilder()
        b.addEllipsoid(0f, 0f, 0f, 0.5f, 0.5f, 0.5f, stacks, slices)
        return b.build()
    }

    fun createUnitCylinder(slices: Int = 16): Mesh3D {
        val b = MeshBuilder()
        b.addCylinder(0f, -0.5f, 0f, 0.5f, 0.5f, 1f, slices)
        return b.build()
    }

    fun createWheelMesh(): Mesh3D {
        val b = MeshBuilder()
        val slices = 26
        val rOut = 0.5f
        val width = 0.35f
        for (ring in 0..1) {
            val x = if (ring == 0) -width * 0.5f else width * 0.5f
            for (j in 0..slices) {
                val a = 2.0 * PI * j / slices
                val cy = cos(a).toFloat()
                val sz = sin(a).toFloat()
                b.addVertex(x, rOut * cy, rOut * sz, 0f, cy, sz, j.toFloat() / slices, ring.toFloat())
            }
        }
        val row = slices + 1
        for (j in 0 until slices) {
            b.addQuad(j, j + 1, row + j + 1, row + j)
        }
        val cLeft = b.addVertex(-width * 0.5f, 0f, 0f, -1f, 0f, 0f, 0.5f, 0.5f)
        val cRight = b.addVertex(width * 0.5f, 0f, 0f, 1f, 0f, 0f, 0.5f, 0.5f)
        for (j in 0 until slices) {
            b.addTriangle(cLeft, j + 1, j)
            b.addTriangle(cRight, row + j, row + j + 1)
        }
        return b.build()
    }

    fun createCoinMesh(): Mesh3D {
        val b = MeshBuilder()
        b.addCylinder(0f, 0f, 0f, 0.5f, 0.5f, 0.14f, 20, axisZ = true)
        return b.build()
    }

    fun createGroundPlane(width: Float, depth: Float, repeatU: Float = 1f, repeatV: Float = 1f): Mesh3D {
        val b = MeshBuilder()
        val hx = width * 0.5f
        val hz = depth * 0.5f
        val a = b.addVertex(-hx, 0f, hz, 0f, 1f, 0f, 0f, repeatV)
        val c = b.addVertex(hx, 0f, hz, 0f, 1f, 0f, repeatU, repeatV)
        val d = b.addVertex(hx, 0f, -hz, 0f, 1f, 0f, repeatU, 0f)
        val e = b.addVertex(-hx, 0f, -hz, 0f, 1f, 0f, 0f, 0f)
        b.addQuad(a, c, d, e)
        return b.build()
    }

    fun createConeMesh(slices: Int = 14): Mesh3D {
        val b = MeshBuilder()
        b.addCylinder(0f, 0f, 0f, 0.5f, 0.02f, 1f, slices)
        return b.build()
    }

    /**
     * Smooth, gently arched unit train coach roof deck (width 1.0 along X, depth 1.0 along Z)
     * with calibrated UVs matching `createTrainRoofTexture()` so green/red edge stripes sit
     * along both outer flanks and sunlight produces a sleek center specular highlight.
     */
    fun createArchedTrainRoof(segsX: Int = 12): Mesh3D {
        val b = MeshBuilder()
        val archLift = 0.095f
        val baseH = 0.07f
        for (ix in 0..segsX) {
            val u = ix.toFloat() / segsX
            val x = u - 0.5f
            val arch = cos(x * PI).toFloat().coerceAtLeast(0f) * archLift
            val yTop = baseH * 0.5f + arch
            val slopeDx = -sin(x * PI).toFloat() * PI.toFloat() * archLift
            // Front (+Z) and back (-Z) vertices of arched vault
            b.addVertex(x, yTop, 0.5f, -slopeDx, 1f, 0f, u, 1f)
            b.addVertex(x, yTop, -0.5f, -slopeDx, 1f, 0f, u, 0f)
        }
        for (ix in 0 until segsX) {
            val f0 = ix * 2
            val b0 = f0 + 1
            val f1 = f0 + 2
            val b1 = f0 + 3
            b.addQuad(f0, f1, b1, b0)
        }
        // Subtle solid side skirts tying roof cleanly into carriage hull
        b.addBox(-0.485f, -0.01f, 0f, 0.03f, baseH, 1f)
        b.addBox(0.485f, -0.01f, 0f, 0.03f, baseH, 1f)
        return b.build()
    }

    /**
     * Sculpted multi-station tapered wooden Bangladeshi launch/rescue boat hull
     * (pointed curved bow at -Z, gently flared flat transom stern at +Z, hollow open cockpit!).
     */
    fun createCurvedBoatHull(): Mesh3D {
        val b = MeshBuilder()
        val stations = 14
        val len = 5.4f
        val profileHalfW = floatArrayOf(
            0.04f, 0.34f, 0.62f, 0.84f, 0.96f, 1.02f, 1.04f,
            1.04f, 1.02f, 0.98f, 0.94f, 0.90f, 0.84f, 0.78f
        )
        val bowLift = floatArrayOf(
            0.34f, 0.22f, 0.12f, 0.06f, 0.02f, 0.0f, 0.0f,
            0.0f, 0.0f, 0.0f, 0.01f, 0.03f, 0.05f, 0.08f
        )
        for (i in 0 until stations) {
            val t = i.toFloat() / (stations - 1)
            val z = -len * 0.5f + t * len
            val hw = profileHalfW[i]
            val bw = hw * 0.62f
            val lift = bowLift[i]
            val rimY = 0.58f + lift * 0.55f
            val chineY = 0.12f + lift * 0.45f
            val keelY = 0.02f + lift * 0.55f
            // 5 cross-section verts outer/inner rim + chine + keel: leftRim, leftChine, keel, rightChine, rightRim
            b.addVertex(-hw, rimY, z, -0.9f, 0.35f, 0f, 0f, t)
            b.addVertex(-bw, chineY, z, -0.75f, -0.65f, 0f, 0.25f, t)
            b.addVertex(0f, keelY, z, 0f, -1f, 0f, 0.5f, t)
            b.addVertex(bw, chineY, z, 0.75f, -0.65f, 0f, 0.75f, t)
            b.addVertex(hw, rimY, z, 0.9f, 0.35f, 0f, 1f, t)
        }
        for (i in 0 until stations - 1) {
            val a = i * 5
            val c = (i + 1) * 5
            for (s in 0 until 4) {
                b.addQuad(a + s, c + s, c + s + 1, a + s + 1)
            }
            // Inner cockpit floor lip for visible open deck depth
            b.addQuad(a, a + 4, c + 4, c)
        }
        return b.build()
    }

    /**
     * Sculpted curved-edge bus roof crown (smooth chamfered edges, rounded nose brow, AC recess).
     */
    fun createRoundedBusRoofMesh(): Mesh3D {
        val b = MeshBuilder()
        val segs = 10
        val len = 5.4f
        val hw = 1.04f
        for (i in 0..segs) {
            val u = i.toFloat() / segs
            val x = -hw + u * hw * 2f
            val nx = (u - 0.5f) * 2f
            val arch = (1f - nx * nx).coerceAtLeast(0f) * 0.14f
            b.addVertex(x, arch, len * 0.5f, nx * 0.35f, 1f, 0f, u, 1f)
            b.addVertex(x, arch, -len * 0.5f, nx * 0.35f, 1f, 0f, u, 0f)
        }
        for (i in 0 until segs) {
            val f0 = i * 2; val b0 = f0 + 1; val f1 = f0 + 2; val b1 = f0 + 3
            b.addQuad(f0, f1, b1, b0)
        }
        // Rounded brow caps at front & rear
        b.addEllipsoid(0f, 0.0f, -len * 0.48f, hw * 0.99f, 0.15f, 0.30f, 6, 12)
        b.addEllipsoid(0f, 0.0f, len * 0.48f, hw * 0.99f, 0.14f, 0.24f, 6, 12)
        return b.build()
    }

    /**
     * Aerodynamic Bangladesh Railway diesel locomotive sloped nose hood mesh (-Z front).
     */
    fun createSlopedTrainNoseMesh(): Mesh3D {
        val b = MeshBuilder()
        b.addBox(0f, 0.48f, 0f, 2.02f, 0.96f, 2.4f)
        b.addEllipsoid(0f, 0.88f, -1.16f, 1.00f, 0.46f, 0.55f, 8, 12)
        b.addBox(0f, 0.18f, -1.25f, 2.04f, 0.36f, 0.42f)
        return b.build()
    }

    /**
     * Multi-cluster organic leafy tree crown mesh replacing single smooth spheres!
     * Gives natural ragged tropical canopy silhouettes in a SINGLE GPU draw call!
     */
    fun createOrganicTreeCrownMesh(): Mesh3D {
        val b = MeshBuilder()
        b.addEllipsoid(0f, 0.0f, 0f, 1.35f, 0.95f, 1.28f, 7, 10)
        b.addEllipsoid(-0.88f, 0.18f, 0.42f, 0.92f, 0.72f, 0.88f, 6, 9)
        b.addEllipsoid(0.92f, 0.12f, -0.32f, 0.98f, 0.74f, 0.94f, 6, 9)
        b.addEllipsoid(-0.22f, 0.72f, -0.25f, 0.96f, 0.70f, 0.90f, 6, 9)
        b.addEllipsoid(0.32f, -0.24f, 0.76f, 0.78f, 0.56f, 0.76f, 6, 8)
        b.addEllipsoid(-0.45f, -0.18f, -0.78f, 0.82f, 0.58f, 0.80f, 6, 8)
        return b.build()
    }
}
