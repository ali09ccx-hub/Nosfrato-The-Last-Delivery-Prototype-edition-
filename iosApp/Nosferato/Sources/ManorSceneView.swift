import SceneKit
import SwiftUI

struct ManorSceneView: UIViewRepresentable {
    @EnvironmentObject var engine: GameEngine

    func makeUIView(context: Context) -> SCNView {
        let view = SCNView()
        view.backgroundColor = UIColor(red: 0.035, green: 0.027, blue: 0.055, alpha: 1.0)
        view.allowsCameraControl = false
        view.antialiasingMode = .none
        view.preferredFramesPerSecond = 60

        let scene = SCNScene()
        if let sky = UIImage(named: "img_skybox_night_1797168480533.jpg") {
            scene.background.contents = sky
        } else {
            scene.background.contents = UIColor(red: 0.035, green: 0.027, blue: 0.055, alpha: 1.0)
        }
        scene.fogStartDistance = 2.5
        scene.fogEndDistance = 13.0
        scene.fogColor = UIColor(red: 0.04, green: 0.03, blue: 0.06, alpha: 1.0)

        let cameraNode = SCNNode()
        cameraNode.camera = SCNCamera()
        cameraNode.camera?.fieldOfView = 70
        cameraNode.camera?.zNear = 0.08
        cameraNode.camera?.zFar = 35
        scene.rootNode.addChildNode(cameraNode)

        let flashNode = SCNNode()
        flashNode.light = SCNLight()
        flashNode.light?.type = .spot
        flashNode.light?.color = UIColor(red: 1.0, green: 0.94, blue: 0.82, alpha: 1.0)
        flashNode.light?.intensity = 950
        flashNode.light?.spotInnerAngle = 22
        flashNode.light?.spotOuterAngle = 52
        cameraNode.addChildNode(flashNode)

        let ambientNode = SCNNode()
        ambientNode.light = SCNLight()
        ambientNode.light?.type = .ambient
        ambientNode.light?.intensity = 180
        ambientNode.light?.color = UIColor(red: 0.35, green: 0.25, blue: 0.42, alpha: 1.0)
        scene.rootNode.addChildNode(ambientNode)

        let worldGroup = SCNNode()
        worldGroup.name = "worldGroup"
        scene.rootNode.addChildNode(worldGroup)

        view.scene = scene
        context.coordinator.cameraNode = cameraNode
        context.coordinator.flashNode = flashNode
        context.coordinator.worldGroup = worldGroup
        context.coordinator.rebuildGeometry(engine: engine)
        return view
    }

    func updateUIView(_ uiView: SCNView, context: Context) {
        let coord = context.coordinator
        if coord.lastFloor != engine.floor || coord.lastOpenDoorMask != doorMask(engine) {
            coord.rebuildGeometry(engine: engine)
        }
        let eyeY: Float = engine.crouching ? 0.95 : 1.55
        coord.cameraNode?.position = SCNVector3(engine.playerX, eyeY, engine.playerZ)
        coord.cameraNode?.eulerAngles = SCNVector3(engine.playerPitch, -engine.playerYaw - Float.pi * 0.5, 0)
        coord.flashNode?.light?.intensity = engine.flashlightOn ? 950 : 90
        coord.syncDynamicEntities(engine: engine)
    }

    func makeCoordinator() -> Coordinator { Coordinator() }

    private func doorMask(_ engine: GameEngine) -> Int {
        engine.doors.reduce(0) { ($0 << 1) ^ ($1.isOpen ? 1 : 0) }
    }

    final class Coordinator {
        var cameraNode: SCNNode?
        var flashNode: SCNNode?
        var worldGroup: SCNNode?
        var lastFloor: Int = -1
        var lastOpenDoorMask: Int = -1
        private var dynamicNodes: [String: SCNNode] = [:]

        func rebuildGeometry(engine: GameEngine) {
            guard let worldGroup else { return }
            worldGroup.childNodes.forEach { $0.removeFromParentNode() }
            dynamicNodes.removeAll()
            lastFloor = engine.floor
            lastOpenDoorMask = engine.doors.reduce(0) { ($0 << 1) ^ ($1.isOpen ? 1 : 0) }

            let floorPlane = SCNBox(width: 16, height: 0.1, length: 12, chamferRadius: 0)
            floorPlane.firstMaterial?.diffuse.contents = UIColor(red: 0.14, green: 0.11, blue: 0.12, alpha: 1)
            let floorNode = SCNNode(geometry: floorPlane)
            floorNode.position = SCNVector3(8, -0.05, 6)
            worldGroup.addChildNode(floorNode)

            let ceilPlane = SCNBox(width: 16, height: 0.1, length: 12, chamferRadius: 0)
            ceilPlane.firstMaterial?.diffuse.contents = UIColor(red: 0.08, green: 0.06, blue: 0.10, alpha: 1)
            let ceilNode = SCNNode(geometry: ceilPlane)
            ceilNode.position = SCNVector3(8, 3.05, 6)
            worldGroup.addChildNode(ceilNode)

            for gz in 0..<12 {
                for gx in 0..<16 {
                    let ch = engine.tileAt(floor: engine.floor, gx: gx, gz: gz)
                    if ch == "#" {
                        let box = SCNBox(width: 1, height: 3, length: 1, chamferRadius: 0)
                        box.firstMaterial?.diffuse.contents = UIColor(red: 0.28, green: 0.22, blue: 0.24, alpha: 1)
                        let n = SCNNode(geometry: box)
                        n.position = SCNVector3(Float(gx) + 0.5, 1.5, Float(gz) + 0.5)
                        worldGroup.addChildNode(n)
                    } else if ch == "D" || ch == "M" || ch == "E" {
                        let open = engine.doors.first(where: { $0.floor == engine.floor && $0.gx == gx && $0.gz == gz })?.isOpen ?? false
                        if !open {
                            let doorBox = SCNBox(width: 0.96, height: 2.6, length: 0.22, chamferRadius: 0)
                            doorBox.firstMaterial?.diffuse.contents = ch == "M" ? UIColor.systemBlue : UIColor.brown
                            let n = SCNNode(geometry: doorBox)
                            n.position = SCNVector3(Float(gx) + 0.5, 1.3, Float(gz) + 0.5)
                            worldGroup.addChildNode(n)
                        }
                    } else if ch == "W" {
                        let wBox = SCNBox(width: 0.85, height: 2.3, length: 0.75, chamferRadius: 0)
                        wBox.firstMaterial?.diffuse.contents = UIColor(red: 0.28, green: 0.16, blue: 0.10, alpha: 1)
                        let n = SCNNode(geometry: wBox)
                        n.position = SCNVector3(Float(gx) + 0.5, 1.15, Float(gz) + 0.5)
                        worldGroup.addChildNode(n)
                    }
                }
            }
        }

        func syncDynamicEntities(engine: GameEngine) {
            guard let worldGroup else { return }
            for enemy in engine.enemies {
                let key = "enemy_\(enemy.id)"
                let node: SCNNode
                if let existing = dynamicNodes[key] {
                    node = existing
                } else {
                    let body = SCNCapsule(capRadius: 0.26, height: 1.85)
                    body.firstMaterial?.diffuse.contents = enemy.id == "NOSFERATU" ? UIColor.black : UIColor.darkGray
                    node = SCNNode(geometry: body)
                    worldGroup.addChildNode(node)
                    dynamicNodes[key] = node
                }
                node.isHidden = enemy.floor != engine.floor
                node.position = SCNVector3(enemy.x, enemy.tranquilizedTimer > 0 ? 0.3 : 0.95, enemy.z)
                node.eulerAngles = SCNVector3(enemy.tranquilizedTimer > 0 ? Float.pi * 0.5 : 0, -enemy.yaw, 0)
            }
            for item in engine.items {
                let key = "item_\(item.id)"
                let node: SCNNode
                if let existing = dynamicNodes[key] {
                    node = existing
                } else {
                    let sphere = SCNSphere(radius: 0.16)
                    sphere.firstMaterial?.diffuse.contents = UIColor.systemYellow
                    node = SCNNode(geometry: sphere)
                    worldGroup.addChildNode(node)
                    dynamicNodes[key] = node
                }
                node.isHidden = item.picked || item.floor != engine.floor
                node.position = SCNVector3(item.x, 0.22, item.z)
            }
        }
    }
}
