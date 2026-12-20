package com.example.data

object RokPresets {
    /**
     * Tọa độ chuẩn hóa (0f..1f) được tối ưu cho màn hình NGANG (Landscape 16:9 / 20:9 / Tablet)
     * tương thích cả RoK Gamota (com.rok.gp.vn) lẫn RoK Quốc tế (com.lilithgame.roc.gp).
     */
    fun buildDefaultScripts(now: Long = System.currentTimeMillis()): List<MacroScript> = listOf(
        MacroScript(
            id = 0L,
            name = "Thu hoạch tài nguyên nội thành",
            description = "Chạm qua ruộng lúa, xưởng gỗ, mỏ đá và mỏ vàng quanh thành chính (chuẩn màn hình ngang).",
            mode = ScriptMode.PRESET,
            category = "Tài nguyên",
            loopCount = 3,
            speedMultiplier = 1.0f,
            jitterMs = 45L,
            jitterPx = 8,
            updatedAt = now - 1000L,
            steps = listOf(
                MacroStep(orderIndex = 0, actionType = StepActionType.TAP, startX = 0.24f, startY = 0.56f, delayBeforeMs = 450L, durationMs = 80L, label = "Ruộng lúa Tây"),
                MacroStep(orderIndex = 1, actionType = StepActionType.TAP, startX = 0.72f, startY = 0.19f, delayBeforeMs = 380L, durationMs = 80L, label = "Ruộng lúa Đông Bắc"),
                MacroStep(orderIndex = 2, actionType = StepActionType.TAP, startX = 0.14f, startY = 0.24f, delayBeforeMs = 380L, durationMs = 80L, label = "Xưởng gỗ Tây Bắc"),
                MacroStep(orderIndex = 3, actionType = StepActionType.TAP, startX = 0.15f, startY = 0.76f, delayBeforeMs = 420L, durationMs = 80L, label = "Mỏ đá Tây Nam"),
                MacroStep(orderIndex = 4, actionType = StepActionType.TAP, startX = 0.85f, startY = 0.74f, delayBeforeMs = 420L, durationMs = 80L, label = "Mỏ vàng Đông Nam"),
                MacroStep(orderIndex = 5, actionType = StepActionType.TAP, startX = 0.54f, startY = 0.87f, delayBeforeMs = 400L, durationMs = 80L, label = "Ruộng lúa Nam"),
            ),
        ),
        MacroScript(
            id = 0L,
            name = "Trợ giúp liên minh liên tục",
            description = "Nhấn nút bắt tay trợ giúp góc phải dưới và pháo đài liên minh trên bản đồ ngang.",
            mode = ScriptMode.PRESET,
            category = "Liên minh",
            loopCount = 5,
            speedMultiplier = 1.0f,
            jitterMs = 60L,
            jitterPx = 6,
            updatedAt = now - 2000L,
            steps = listOf(
                MacroStep(orderIndex = 0, actionType = StepActionType.TAP, startX = 0.80f, startY = 0.49f, delayBeforeMs = 500L, durationMs = 90L, label = "Trung tâm Liên minh"),
                MacroStep(orderIndex = 1, actionType = StepActionType.TAP, startX = 0.82f, startY = 0.79f, delayBeforeMs = 600L, durationMs = 80L, repeatCount = 2, label = "Nút bắt tay trợ giúp"),
                MacroStep(orderIndex = 2, actionType = StepActionType.WAIT, startX = 0.50f, startY = 0.50f, delayBeforeMs = 1500L, durationMs = 100L, label = "Chờ đợt trợ giúp mới"),
            ),
        ),
        MacroScript(
            id = 0L,
            name = "Huấn luyện lính 4 trại",
            description = "Lần lượt thu quân và huấn luyện Bộ binh, Kỵ binh, Cung thủ và Xe công thành.",
            mode = ScriptMode.PRESET,
            category = "Quân đội",
            loopCount = 1,
            speedMultiplier = 1.0f,
            jitterMs = 50L,
            jitterPx = 7,
            updatedAt = now - 3000L,
            steps = listOf(
                MacroStep(orderIndex = 0, actionType = StepActionType.TAP, startX = 0.39f, startY = 0.31f, delayBeforeMs = 500L, durationMs = 80L, label = "Trại Bộ binh"),
                MacroStep(orderIndex = 1, actionType = StepActionType.TAP, startX = 0.61f, startY = 0.31f, delayBeforeMs = 550L, durationMs = 80L, label = "Trại Kỵ binh"),
                MacroStep(orderIndex = 2, actionType = StepActionType.TAP, startX = 0.39f, startY = 0.69f, delayBeforeMs = 550L, durationMs = 80L, label = "Trại Cung thủ"),
                MacroStep(orderIndex = 3, actionType = StepActionType.TAP, startX = 0.61f, startY = 0.69f, delayBeforeMs = 550L, durationMs = 80L, label = "Xưởng Xe công thành"),
                MacroStep(orderIndex = 4, actionType = StepActionType.BACK, startX = 0.08f, startY = 0.14f, delayBeforeMs = 450L, durationMs = 100L, label = "Đóng bảng huấn luyện"),
            ),
        ),
        MacroScript(
            id = 0L,
            name = "Quét bản đồ & tìm Man rợ",
            description = "Mở kính lúp tìm kiếm góc trái dưới, vuốt ngang bản đồ và nhấn giữ chọn Man rợ.",
            mode = ScriptMode.PRESET,
            category = "Chiến đấu",
            loopCount = 2,
            speedMultiplier = 1.0f,
            jitterMs = 55L,
            jitterPx = 10,
            updatedAt = now - 4000L,
            steps = listOf(
                MacroStep(orderIndex = 0, actionType = StepActionType.TAP, startX = 0.07f, startY = 0.78f, delayBeforeMs = 450L, durationMs = 80L, label = "Kính lúp tìm kiếm"),
                MacroStep(orderIndex = 1, actionType = StepActionType.SWIPE, startX = 0.74f, startY = 0.52f, endX = 0.28f, endY = 0.42f, delayBeforeMs = 600L, durationMs = 360L, label = "Vuốt ngang dã ngoại"),
                MacroStep(orderIndex = 2, actionType = StepActionType.LONG_PRESS, startX = 0.50f, startY = 0.48f, delayBeforeMs = 550L, durationMs = 550L, label = "Nhấn giữ chọn Man rợ"),
                MacroStep(orderIndex = 3, actionType = StepActionType.TAP, startX = 0.63f, startY = 0.58f, delayBeforeMs = 500L, durationMs = 90L, label = "Tạo đội hình tấn công"),
                MacroStep(orderIndex = 4, actionType = StepActionType.SCREENSHOT, startX = 0.90f, startY = 0.14f, delayBeforeMs = 450L, durationMs = 120L, label = "Chụp báo cáo"),
            ),
        ),
        MacroScript(
            id = 0L,
            name = "Nhận quà VIP & Hòm thư",
            description = "Mở biểu tượng VIP góc trái trên, nhận rương ngày rồi mở Hòm thư góc phải dưới.",
            mode = ScriptMode.PRESET,
            category = "Hàng ngày",
            loopCount = 1,
            speedMultiplier = 1.0f,
            jitterMs = 30L,
            jitterPx = 5,
            updatedAt = now - 5000L,
            steps = listOf(
                MacroStep(orderIndex = 0, actionType = StepActionType.TAP, startX = 0.09f, startY = 0.14f, delayBeforeMs = 450L, durationMs = 80L, label = "Mở VIP"),
                MacroStep(orderIndex = 1, actionType = StepActionType.TAP, startX = 0.72f, startY = 0.28f, delayBeforeMs = 500L, durationMs = 80L, label = "Nhận rương VIP ngày"),
                MacroStep(orderIndex = 2, actionType = StepActionType.BACK, startX = 0.08f, startY = 0.14f, delayBeforeMs = 420L, durationMs = 100L, label = "Đóng cửa sổ VIP"),
                MacroStep(orderIndex = 3, actionType = StepActionType.TAP, startX = 0.89f, startY = 0.88f, delayBeforeMs = 450L, durationMs = 80L, label = "Mở Hòm thư"),
                MacroStep(orderIndex = 4, actionType = StepActionType.TAP, startX = 0.20f, startY = 0.88f, delayBeforeMs = 480L, durationMs = 80L, label = "Đọc & nhận tất cả"),
            ),
        ),
    )
}
