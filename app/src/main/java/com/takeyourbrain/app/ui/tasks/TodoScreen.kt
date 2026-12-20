package com.takeyourbrain.app.ui.tasks

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.takeyourbrain.app.R
import com.takeyourbrain.app.domain.TodoTiles
import com.takeyourbrain.app.ui.common.AppAlertDialog
import com.takeyourbrain.app.ui.common.ArrowLoader
import com.takeyourbrain.app.ui.common.EmptyState
import com.takeyourbrain.app.ui.common.IconBadge
import com.takeyourbrain.app.ui.common.clearTopBarColors
import com.takeyourbrain.app.ui.navigation.LocalBottomBarSpace
import com.takeyourbrain.app.ui.navigation.LocalHapticsEnabled

/** Название списка задач: своё или "Задачи" у первого списка без имени. */
@Composable
fun listTitle(name: String?): String = name?.takeIf { it.isNotBlank() } ?: stringResource(R.string.todo_tasks)

/**
 * Вкладка "Дела": крупные плитки — ежедневник, списки задач (сколько угодно, с любым названием), покупки, фокус.
 * Карандаш включает настройку (вокруг него зелёный кружок, рядом "+"): плитки дрожат, их можно зажать и
 * перетащить в любое место, а снизу появляется корзина — брошенная туда плитка убирается. Нажатие на свой
 * список в этом режиме — переименовать. "+" — новый список или вернуть убранную плитку.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodoScreen(
    onOpenList: (listId: Long) -> Unit,
    onOpenShopping: () -> Unit,
    onOpenFocus: () -> Unit,
    onOpenPlanner: () -> Unit,
    viewModel: TodoViewModel = viewModel(factory = TodoViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableStateOf(false) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<TodoTileUi?>(null) }
    var deleting by remember { mutableStateOf<TodoTileUi?>(null) }
    // Плитки, брошенные в корзину: прячем сразу, не дожидаясь, пока обновится состояние
    var gone by remember { mutableStateOf(emptySet<String>()) }
    LaunchedEffect(state.tiles) { gone = gone.filterTo(HashSet()) { key -> state.tiles.any { it.key == key && !it.hidden } } }

    BackHandler(enabled = editing) { editing = false }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = clearTopBarColors(),
                title = { Text(stringResource(R.string.nav_todo)) },
                actions = {
                    AnimatedVisibility(visible = editing, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
                        IconButton(onClick = {
                            // Нечего возвращать — сразу новый список
                            if (state.tiles.any { it.hidden }) adding = true else creating = true
                        }) {
                            Icon(painterResource(R.drawable.ic_add), stringResource(R.string.todo_add))
                        }
                    }
                    PencilButton(editing = editing, onClick = { editing = !editing })
                }
            )
        }
    ) { padding ->
        if (state.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { ArrowLoader() }
        } else {
            TileBoard(
                state = state,
                gone = gone,
                editing = editing,
                onOpen = { tile ->
                    when {
                        tile.listId != null -> onOpenList(tile.listId)
                        tile.key == TodoTiles.SHOPPING -> onOpenShopping()
                        tile.key == TodoTiles.FOCUS -> onOpenFocus()
                        tile.key == TodoTiles.PLANNER -> onOpenPlanner()
                    }
                },
                onTapInEdit = { tile -> if (tile.listId != null) renaming = tile },
                onSaveOrder = viewModel::saveOrder,
                onTrash = { tile ->
                    gone = gone + tile.key
                    // Встроенную плитку просто прячем, свой список — спрашиваем: удалить или спрятать
                    if (tile.listId == null) viewModel.setHidden(tile.key, true) else deleting = tile
                },
                modifier = Modifier.padding(padding)
            )
        }
    }

    if (adding) {
        AddTileDialog(
            hidden = state.tiles.filter { it.hidden },
            state = state,
            onNewList = {
                adding = false
                creating = true
            },
            onShow = { tile ->
                viewModel.setHidden(tile.key, false)
                adding = false
            },
            onDismiss = { adding = false }
        )
    }
    if (creating) {
        ListNameDialog(
            title = stringResource(R.string.todo_new_list),
            initial = "",
            onConfirm = { name ->
                viewModel.createList(name)
                creating = false
            },
            onDismiss = { creating = false }
        )
    }
    renaming?.let { tile ->
        ListNameDialog(
            title = stringResource(R.string.todo_rename),
            initial = tile.listName.orEmpty().ifBlank { stringResource(R.string.todo_tasks) },
            onConfirm = { name ->
                tile.listId?.let { viewModel.renameList(it, name) }
                renaming = null
            },
            onDismiss = { renaming = null }
        )
    }
    deleting?.let { tile ->
        val cancel = {
            gone = gone - tile.key
            deleting = null
        }
        AppAlertDialog(
            onDismissRequest = cancel,
            icon = { Icon(painterResource(R.drawable.ic_delete), contentDescription = null) },
            title = { Text(stringResource(R.string.todo_delete_list_title, listTitle(tile.listName))) },
            text = { Text(pluralStringResource(R.plurals.todo_delete_list_text, tile.active, tile.active)) },
            confirmButton = {
                TextButton(onClick = {
                    tile.listId?.let(viewModel::deleteList)
                    deleting = null
                }) { Text(stringResource(R.string.todo_delete_list)) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = cancel) { Text(stringResource(R.string.dialog_cancel)) }
                    TextButton(onClick = {
                        viewModel.setHidden(tile.key, true)
                        deleting = null
                    }) { Text(stringResource(R.string.todo_hide)) }
                }
            }
        )
    }
}

/** Где что лежит на экране — нужно, чтобы понять, над какой плиткой палец и не над корзиной ли он. */
private class BoardGeometry {
    var outer: LayoutCoordinates? = null            // всё поле вкладки (в нём рисуем поднятую плитку)
    var coords: LayoutCoordinates? = null           // сама сетка (координаты пальца — в ней)
    val rects = HashMap<String, Rect>()              // плитки внутри сетки
    var trash: Rect? = null                          // корзина, в координатах всего окна
    var suppressClick = false                        // после перетаскивания отпускание пальца — не нажатие
}

/**
 * Сетка плиток по две. В режиме настройки плитки дрожат; долгое нажатие поднимает плитку, и она едет за пальцем,
 * остальные расступаются. Внизу — корзина.
 */
@Composable
private fun TileBoard(
    state: TodoUiState,
    gone: Set<String>,
    editing: Boolean,
    onOpen: (TodoTileUi) -> Unit,
    onTapInEdit: (TodoTileUi) -> Unit,
    onSaveOrder: (List<String>) -> Unit,
    onTrash: (TodoTileUi) -> Unit,
    modifier: Modifier = Modifier,
) {
    val visible = state.tiles.filter { !it.hidden && it.key !in gone }
    val board = remember { BoardGeometry() }
    val haptic = LocalHapticFeedback.current
    val haptics = LocalHapticsEnabled.current
    val density = LocalDensity.current

    var dragKey by remember { mutableStateOf<String?>(null) }
    var finger by remember { mutableStateOf(Offset.Zero) }
    var grab by remember { mutableStateOf(Offset.Zero) }
    var overTrash by remember { mutableStateOf(false) }
    // Порядок, пока тянем (и сразу после — пока не пришло сохранённое)
    var localOrder by remember { mutableStateOf<List<String>?>(null) }
    LaunchedEffect(state.tiles) { if (dragKey == null) localOrder = null }
    LaunchedEffect(editing) { if (!editing) localOrder = null }

    val byKey = visible.associateBy { it.key }
    val shown = localOrder?.let { keys -> keys.mapNotNull { byKey[it] } + visible.filter { it.key !in keys } } ?: visible

    // Свежие значения для обработчика жестов: он запускается один раз
    val currentShown by rememberUpdatedState(shown)
    val currentTiles by rememberUpdatedState(state.tiles)
    val currentSave by rememberUpdatedState(onSaveOrder)
    val currentTrash by rememberUpdatedState(onTrash)

    fun tick(type: HapticFeedbackType) {
        if (haptics) haptic.performHapticFeedback(type)
    }

    // Дрожание: плитки качаются туда-сюда, соседние — в разные стороны
    val wiggle = if (editing) {
        rememberInfiniteTransition(label = "wiggle").animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(WIGGLE_MS, easing = LinearEasing), RepeatMode.Reverse),
            label = "wiggle"
        ).value
    } else {
        0f
    }

    Box(modifier.fillMaxSize().onGloballyPositioned { board.outer = it }) {
        if (visible.isEmpty() && !editing) {
            EmptyState(stringResource(R.string.todo_all_hidden), Modifier.padding(16.dp))
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Box(
                Modifier
                    .padding(16.dp)
                    .onGloballyPositioned { board.coords = it }
                    .pointerInput(editing) {
                        if (!editing) return@pointerInput
                        detectDragGesturesAfterLongPress(
                            onDragStart = { p ->
                                val hit = board.rects.entries.firstOrNull { it.value.contains(p) } ?: return@detectDragGesturesAfterLongPress
                                localOrder = currentShown.map { it.key }
                                dragKey = hit.key
                                finger = p
                                grab = p - hit.value.topLeft
                                overTrash = false
                                board.suppressClick = true
                                tick(HapticFeedbackType.GestureThresholdActivate)
                            },
                            onDrag = { change, amount ->
                                val key = dragKey ?: return@detectDragGesturesAfterLongPress
                                change.consume()
                                finger += amount
                                // Над корзиной?
                                val inRoot = board.coords?.localToRoot(finger)
                                val nowOver = inRoot != null && board.trash?.inflate(TRASH_SLOP_PX)?.contains(inRoot) == true
                                if (nowOver != overTrash) {
                                    overTrash = nowOver
                                    if (nowOver) tick(HapticFeedbackType.SegmentTick)
                                }
                                if (nowOver) return@detectDragGesturesAfterLongPress
                                // Над другой плиткой — ставим нашу на её место
                                val target = board.rects.entries.firstOrNull { it.key != key && it.value.contains(finger) }?.key
                                val keys = localOrder ?: return@detectDragGesturesAfterLongPress
                                if (target != null) {
                                    val from = keys.indexOf(key)
                                    val to = keys.indexOf(target)
                                    if (from >= 0 && to >= 0) {
                                        localOrder = keys.toMutableList().apply { add(to, removeAt(from)) }
                                        tick(HapticFeedbackType.SegmentFrequentTick)
                                    }
                                }
                            },
                            onDragEnd = {
                                val key = dragKey
                                val tile = currentTiles.firstOrNull { it.key == key }
                                if (overTrash && tile != null) {
                                    tick(HapticFeedbackType.Confirm)
                                    currentTrash(tile)
                                } else {
                                    tick(HapticFeedbackType.GestureEnd)
                                    // Скрытые плитки сохраняем в конце: порядок видимых — как на экране
                                    val keys = localOrder.orEmpty()
                                    currentSave(keys + currentTiles.map { it.key }.filter { it !in keys })
                                }
                                dragKey = null
                                overTrash = false
                                board.suppressClick = false
                            },
                            onDragCancel = {
                                dragKey = null
                                overTrash = false
                                localOrder = null
                                board.suppressClick = false
                            }
                        )
                    }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(TILE_GAP)) {
                    shown.chunked(2).forEachIndexed { rowIndex, row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(TILE_GAP)) {
                            row.forEachIndexed { colIndex, tile ->
                                val look = tileLook(tile, state)
                                val sign = if ((rowIndex + colIndex) % 2 == 0) 1f else -1f
                                Tile(
                                    icon = look.icon,
                                    title = look.title,
                                    subtitle = look.subtitle,
                                    detail = look.detail,
                                    onClick = {
                                        when {
                                            board.suppressClick -> Unit
                                            editing -> onTapInEdit(tile)
                                            else -> onOpen(tile)
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .onGloballyPositioned { c ->
                                            board.coords?.let { board.rects[tile.key] = it.localBoundingBoxOf(c) }
                                        }
                                        .graphicsLayer {
                                            // Поднятую плитку рисуем отдельно над сеткой, здесь — пустое место
                                            alpha = if (tile.key == dragKey) 0f else 1f
                                            rotationZ = wiggle * WIGGLE_DEGREES * sign
                                        }
                                )
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
            Spacer(Modifier.height(LocalBottomBarSpace.current + 16.dp))
        }

        // Корзина — появляется, только пока плитку тянут
        AnimatedVisibility(
            visible = dragKey != null,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = LocalBottomBarSpace.current + 24.dp)
        ) {
            TrashBubble(
                active = overTrash,
                modifier = Modifier.onGloballyPositioned { board.trash = it.boundsInRoot() }
            )
        }

        // Поднятая плитка едет за пальцем — поверх всего, в том числе корзины
        val dragged = shown.firstOrNull { it.key == dragKey }
        val rect = dragKey?.let { board.rects[it] }
        if (dragged != null && rect != null) {
            val look = tileLook(dragged, state)
            val scale by animateFloatAsState(if (overTrash) 0.5f else 1.05f, label = "lift")
            Tile(
                icon = look.icon,
                title = look.title,
                subtitle = look.subtitle,
                detail = look.detail,
                onClick = {},
                modifier = Modifier
                    .offset {
                        // Палец — в координатах сетки, рисуем — в координатах всего поля
                        val inBoard = finger - grab
                        val outer = board.outer
                        val grid = board.coords
                        (if (outer != null && grid != null) outer.localPositionOf(grid, inBoard) else inBoard).round()
                    }
                    .size(with(density) { rect.width.toDp() }, with(density) { rect.height.toDp() })
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        alpha = if (overTrash) 0.7f else 1f
                    }
            )
        }
    }
}

/** Карандаш: в режиме настройки от него расплывается зелёный кружок, при выходе — сужается обратно. */
@Composable
private fun PencilButton(editing: Boolean, onClick: () -> Unit) {
    val grow by animateFloatAsState(
        targetValue = if (editing) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "pencil"
    )
    val circle = MaterialTheme.colorScheme.primaryContainer
    val tint = lerp(LocalContentColor.current, MaterialTheme.colorScheme.onPrimaryContainer, grow.coerceIn(0f, 1f))
    IconButton(
        onClick = onClick,
        modifier = Modifier.drawBehind {
            if (grow > 0f) drawCircle(circle, radius = PENCIL_CIRCLE.toPx() * grow)
        }
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_edit),
            contentDescription = stringResource(if (editing) R.string.todo_edit_done else R.string.todo_edit),
            tint = tint
        )
    }
}

private val PENCIL_CIRCLE = 22.dp

/** Круглая корзина внизу; когда плитка над ней — крупнее и красная. */
@Composable
private fun TrashBubble(active: Boolean, modifier: Modifier = Modifier) {
    val size by animateDpAsState(if (active) 60.dp else 48.dp, label = "trash")
    Surface(
        shape = CircleShape,
        color = if (active) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceBright,
        contentColor = if (active) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface,
        shadowElevation = 4.dp,
        modifier = modifier.size(size)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_delete), contentDescription = stringResource(R.string.todo_trash))
        }
    }
}

/** "+": новый список или вернуть убранную плитку. */
@Composable
private fun AddTileDialog(
    hidden: List<TodoTileUi>,
    state: TodoUiState,
    onNewList: () -> Unit,
    onShow: (TodoTileUi) -> Unit,
    onDismiss: () -> Unit,
) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.todo_add)) },
        text = {
            Column {
                AddRow(icon = R.drawable.ic_add, title = stringResource(R.string.todo_new_list), onClick = onNewList)
                Text(
                    text = stringResource(R.string.todo_bring_back),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                )
                hidden.forEach { tile ->
                    val look = tileLook(tile, state)
                    AddRow(icon = look.icon, title = look.title, onClick = { onShow(tile) })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.dialog_cancel)) }
        }
    )
}

@Composable
private fun AddRow(@DrawableRes icon: Int, title: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon)
        Spacer(Modifier.width(12.dp))
        Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private val TILE_GAP = 12.dp
private const val WIGGLE_MS = 130
private const val WIGGLE_DEGREES = 1.5f
private const val TRASH_SLOP_PX = 48f

/** Как выглядит плитка: иконка и подписи. */
private data class TileLook(@param:DrawableRes val icon: Int, val title: String, val subtitle: String, val detail: String?)

@Composable
private fun tileLook(tile: TodoTileUi, state: TodoUiState): TileLook = when {
    tile.listId != null -> TileLook(
        icon = R.drawable.ic_todo,
        title = listTitle(tile.listName),
        subtitle = if (tile.active == 0) {
            stringResource(R.string.todo_tasks_empty)
        } else {
            pluralStringResource(R.plurals.todo_tasks_count, tile.active, tile.active)
        },
        detail = tile.nextFireAt?.let { stringResource(R.string.todo_next, whenText(it)) }
    )
    tile.key == TodoTiles.PLANNER -> TileLook(
        icon = R.drawable.ic_planner,
        title = stringResource(R.string.planner_title),
        subtitle = if (state.plannerTotal == 0) {
            stringResource(R.string.planner_tile_empty)
        } else {
            stringResource(R.string.planner_tile_progress, state.plannerDone, state.plannerTotal)
        },
        detail = null
    )
    tile.key == TodoTiles.SHOPPING -> TileLook(
        icon = R.drawable.ic_cart,
        title = stringResource(R.string.todo_shopping),
        subtitle = if (state.toBuy == 0) {
            stringResource(R.string.todo_shopping_empty)
        } else {
            pluralStringResource(R.plurals.todo_shopping_count, state.toBuy, state.toBuy)
        },
        detail = null
    )
    else -> TileLook(
        icon = R.drawable.ic_focus,
        title = stringResource(R.string.nav_focus),
        subtitle = state.focusEndsAt?.let { stringResource(R.string.todo_focus_active, whenText(it)) }
            ?: stringResource(R.string.todo_focus_idle),
        detail = null
    )
}

/** Окно с полем: название нового списка или новое название. */
@Composable
private fun ListNameDialog(title: String, initial: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(initial) }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(MAX_NAME) },
                label = { Text(stringResource(R.string.todo_list_name)) },
                placeholder = { Text(stringResource(R.string.todo_list_name_example)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name) }, enabled = name.isNotBlank()) {
                Text(stringResource(R.string.dialog_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.dialog_cancel)) }
        }
    )
}

private const val MAX_NAME = 40

/** Квадратная скруглённая плитка: иконка в кружке, название и подписи. */
@Composable
private fun Tile(
    @DrawableRes icon: Int,
    title: String,
    subtitle: String,
    detail: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        modifier = modifier.aspectRatio(1f)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = if (detail == null) 2 else 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                // Без нижней строки место есть: при крупном шрифте подпись не обрезается
                maxLines = if (detail == null) 2 else 1,
                overflow = TextOverflow.Ellipsis
            )
            if (detail != null) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
