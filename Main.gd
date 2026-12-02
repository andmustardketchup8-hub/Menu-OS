extends Node3D

const PANEL_DISTANCE := 1.65
const PANEL_WIDTH := 1.48
const PANEL_HEIGHT := 0.92
const CYAN := Color(0.12, 0.72, 1.0)
const PURPLE := Color(0.48, 0.28, 1.0)

var xr_origin: XROrigin3D
var camera: XRCamera3D
var panel: Node3D
var content: Node3D
var active_page := "HOME"
var status_label: Label3D
var cursor: MeshInstance3D
var left_ray: RayCast3D
var right_ray: RayCast3D
var last_pressed := false
var app_tiles: Array[Area3D] = []

func _ready() -> void:
    _build_xr_rig()
    _build_environment()
    _build_menu()
    _refresh_page()
    _try_start_openxr()

func _try_start_openxr() -> void:
    var xr_interface = XRServer.find_interface("OpenXR")
    if xr_interface and xr_interface.is_initialized():
        get_viewport().use_xr = true
        return
    if xr_interface and xr_interface.initialize():
        get_viewport().use_xr = true
    else:
        push_warning("OpenXR could not initialize. Menu OS will show a desktop preview.")

func _build_xr_rig() -> void:
    xr_origin = XROrigin3D.new()
    xr_origin.name = "XROrigin3D"
    add_child(xr_origin)
    camera = XRCamera3D.new()
    camera.name = "XRCamera3D"
    camera.position.y = 1.65
    xr_origin.add_child(camera)

    var left = XRController3D.new()
    left.name = "LeftHand"
    left.tracker = "left_hand"
    xr_origin.add_child(left)
    left_ray = RayCast3D.new()
    left_ray.target_position = Vector3(0, 0, -4)
    left_ray.enabled = true
    left.add_child(left_ray)

    var right = XRController3D.new()
    right.name = "RightHand"
    right.tracker = "right_hand"
    xr_origin.add_child(right)
    right_ray = RayCast3D.new()
    right_ray.target_position = Vector3(0, 0, -4)
    right_ray.enabled = true
    right.add_child(right_ray)

    var floor = StaticBody3D.new()
    floor.name = "Floor"
    var floor_mesh = MeshInstance3D.new()
    var plane = PlaneMesh.new()
    plane.size = Vector2(20, 20)
    floor_mesh.mesh = plane
    floor_mesh.position.y = -0.02
    floor.add_child(floor_mesh)
    var collision = CollisionShape3D.new()
    var shape = BoxShape3D.new()
    shape.size = Vector3(20, 0.04, 20)
    collision.shape = shape
    collision.position.y = -0.02
    floor.add_child(collision)
    add_child(floor)

func _build_environment() -> void:
    var world = WorldEnvironment.new()
    var env = Environment.new()
    env.background_mode = Environment.BG_SKY
    var sky = Sky.new()
    var sky_mat = ProceduralSkyMaterial.new()
    sky_mat.sky_top_color = Color(0.015, 0.025, 0.08)
    sky_mat.sky_horizon_color = Color(0.055, 0.07, 0.16)
    sky_mat.ground_bottom_color = Color(0.008, 0.012, 0.035)
    sky_mat.ground_horizon_color = Color(0.025, 0.035, 0.08)
    sky.sky_material = sky_mat
    env.sky = sky
    env.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR
    env.ambient_light_color = Color(0.22, 0.3, 0.5)
    env.ambient_light_energy = 0.8
    world.environment = env
    add_child(world)
    var light = DirectionalLight3D.new()
    light.rotation_degrees = Vector3(-45, -25, 0)
    light.light_energy = 0.7
    add_child(light)

func _build_menu() -> void:
    panel = Node3D.new()
    panel.name = "FloatingUniversalMenu"
    panel.position = Vector3(0, 1.62, -PANEL_DISTANCE)
    add_child(panel)

    var backing = MeshInstance3D.new()
    var box = BoxMesh.new()
    box.size = Vector3(PANEL_WIDTH, PANEL_HEIGHT, 0.045)
    backing.mesh = box
    var mat = StandardMaterial3D.new()
    mat.albedo_color = Color(0.018, 0.027, 0.065, 0.96)
    mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
    mat.metallic = 0.28
    mat.roughness = 0.24
    backing.material_override = mat
    panel.add_child(backing)

    var glow = MeshInstance3D.new()
    var rim = BoxMesh.new()
    rim.size = Vector3(PANEL_WIDTH + 0.018, PANEL_HEIGHT + 0.018, 0.025)
    glow.mesh = rim
    glow.position.z = 0.028
    var rim_mat = StandardMaterial3D.new()
    rim_mat.albedo_color = Color(CYAN, 0.8)
    rim_mat.emission_enabled = true
    rim_mat.emission = CYAN
    rim_mat.emission_energy_multiplier = 0.65
    glow.material_override = rim_mat
    panel.add_child(glow)

    _add_label(panel, "MENU OS", Vector3(-0.65, 0.35, -0.035), 0.075, Color.WHITE)
    _add_label(panel, "UNIVERSAL VR DASHBOARD", Vector3(-0.64, 0.265, -0.035), 0.022, CYAN)
    status_label = _add_label(panel, "QUEST  •  READY", Vector3(0.36, 0.35, -0.035), 0.026, Color(0.72, 0.82, 1.0))
    var divider = MeshInstance3D.new()
    var div_mesh = BoxMesh.new()
    div_mesh.size = Vector3(1.34, 0.006, 0.008)
    divider.mesh = div_mesh
    divider.position = Vector3(0, 0.205, -0.035)
    var div_mat = StandardMaterial3D.new()
    div_mat.albedo_color = Color(CYAN, 0.75)
    div_mat.emission_enabled = true
    div_mat.emission = CYAN
    divider.material_override = div_mat
    panel.add_child(divider)

    var nav_y := 0.105
    _add_button("HOME", Vector3(-0.49, nav_y, -0.06), Vector2(0.25, 0.09), CYAN, "HOME")
    _add_button("LIBRARY", Vector3(-0.16, nav_y, -0.06), Vector2(0.28, 0.09), PURPLE, "LIBRARY")
    _add_button("RECENT", Vector3(0.18, nav_y, -0.06), Vector2(0.27, 0.09), PURPLE, "RECENT")
    _add_button("SETTINGS", Vector3(0.51, nav_y, -0.06), Vector2(0.27, 0.09), PURPLE, "SETTINGS")
    content = Node3D.new()
    content.name = "PageContent"
    panel.add_child(content)

func _add_label(parent: Node3D, value: String, pos: Vector3, size: float, color: Color) -> Label3D:
    var label = Label3D.new()
    label.text = value
    label.position = pos
    label.font_size = 48
    label.pixel_size = size / 48.0
    label.modulate = color
    label.no_depth_test = true
    parent.add_child(label)
    return label

func _add_button(title: String, pos: Vector3, size: Vector2, color: Color, page: String) -> void:
    var area = Area3D.new()
    area.position = pos
    area.set_meta("page", page)
    var mesh = MeshInstance3D.new()
    var shape_mesh = BoxMesh.new()
    shape_mesh.size = Vector3(size.x, size.y, 0.025)
    mesh.mesh = shape_mesh
    var material = StandardMaterial3D.new()
    material.albedo_color = Color(0.035, 0.075, 0.15)
    material.emission_enabled = true
    material.emission = color
    material.emission_energy_multiplier = 0.25
    mesh.material_override = material
    area.add_child(mesh)
    var collision = CollisionShape3D.new()
    var box = BoxShape3D.new()
    box.size = Vector3(size.x, size.y, 0.06)
    collision.shape = box
    area.add_child(collision)
    _add_label(area, title, Vector3(-size.x * 0.34, -0.012, -0.022), 0.025, Color.WHITE)
    area.input_ray_pickable = true
    area.set_meta("menu_button", true)
    panel.add_child(area)
    app_tiles.append(area)

func _refresh_page() -> void:
    for child in content.get_children():
        child.queue_free()
    match active_page:
        "HOME":
            _add_label(content, "WELCOME TO YOUR SPACE", Vector3(-0.63, -0.04, -0.045), 0.035, Color.WHITE)
            _add_label(content, "Your headset. Your apps. One place.", Vector3(-0.63, -0.105, -0.045), 0.022, Color(0.66, 0.75, 0.92))
            _add_card("QUICK SETTINGS", "Wi-Fi  •  Bluetooth  •  Display", Vector3(-0.36, -0.22, -0.05), CYAN)
            _add_card("YOUR LIBRARY", "Browse installed applications", Vector3(0.36, -0.22, -0.05), PURPLE)
        "LIBRARY":
            _add_label(content, "APP LIBRARY", Vector3(-0.63, -0.035, -0.045), 0.04, Color.WHITE)
            _add_label(content, "Installed app discovery will be connected through the Quest Android bridge.", Vector3(-0.63, -0.12, -0.045), 0.018, Color(0.72, 0.8, 0.94))
            _add_card("ALL APPS", "Launchable apps • Favorites • Search", Vector3(-0.36, -0.23, -0.05), CYAN)
            _add_card("UNKNOWN SOURCES", "Sideloaded app shortcuts", Vector3(0.36, -0.23, -0.05), PURPLE)
        "RECENT":
            _add_label(content, "RECENTLY USED", Vector3(-0.63, -0.04, -0.045), 0.04, Color.WHITE)
            _add_label(content, "Your recent app activity will appear here.", Vector3(-0.63, -0.12, -0.045), 0.022, Color(0.72, 0.8, 0.94))
        "SETTINGS":
            _add_label(content, "MENU OS SETTINGS", Vector3(-0.63, -0.04, -0.045), 0.04, Color.WHITE)
            _add_label(content, "Comfort • Interface scale • Theme • Panel position", Vector3(-0.63, -0.12, -0.045), 0.021, Color(0.72, 0.8, 0.94))
            _add_card("NEON BLUE", "Current accent theme", Vector3(-0.36, -0.23, -0.05), CYAN)
            _add_card("PURPLE GLOW", "Alternative accent", Vector3(0.36, -0.23, -0.05), PURPLE)

func _add_card(title: String, subtitle: String, pos: Vector3, accent: Color) -> void:
    var card = Node3D.new()
    card.position = pos
    content.add_child(card)
    var mesh = MeshInstance3D.new()
    var box = BoxMesh.new()
    box.size = Vector3(0.62, 0.19, 0.025)
    mesh.mesh = box
    var mat = StandardMaterial3D.new()
    mat.albedo_color = Color(0.035, 0.055, 0.105)
    mat.emission_enabled = true
    mat.emission = accent
    mat.emission_energy_multiplier = 0.16
    mesh.material_override = mat
    card.add_child(mesh)
    _add_label(card, title, Vector3(-0.27, 0.025, -0.025), 0.023, Color.WHITE)
    _add_label(card, subtitle, Vector3(-0.27, -0.045, -0.025), 0.012, Color(0.68, 0.77, 0.92))

func _process(_delta: float) -> void:
    if not is_instance_valid(camera) or not is_instance_valid(panel):
        return
    # Keep the menu comfortably in front of the user's view, like a floating system dashboard.
    var head_forward = -camera.global_transform.basis.z
    var target = camera.global_position + head_forward * PANEL_DISTANCE
    target.y = camera.global_position.y - 0.02
    panel.global_position = panel.global_position.lerp(target, 0.035)
    panel.look_at(camera.global_position, Vector3.UP)
    status_label.text = "QUEST  •  MENU ACTIVE"
    _check_controller_click(left_ray)
    _check_controller_click(right_ray)

func _check_controller_click(ray: RayCast3D) -> void:
    if ray == null:
        return
    ray.force_raycast_update()
    if ray.is_colliding():
        var hit = ray.get_collider()
        if hit is Area3D and hit.has_meta("page"):
            var controller = ray.get_parent()
            var pressed = controller.is_button_pressed("trigger_click")
            if pressed and not last_pressed:
                active_page = str(hit.get_meta("page"))
                _refresh_page()
            last_pressed = pressed
