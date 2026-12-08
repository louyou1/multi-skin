package net.multiskin.skin.screen;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.multiskin.MultiSkinMod;
import net.multiskin.skin.SkinClient;
import net.multiskin.skin.SkinImageSource;
import net.multiskin.skin.SkinManager;
import net.multiskin.skin.fastchoose.SkinPreviewRenderer;
import org.lwjgl.glfw.GLFW;

final class SkinLayerSelectionScreen extends Screen {
    private static final int ROW_HEIGHT = 22;
    private static final Set<Path> OPEN_LAYER_FOLDERS = new HashSet<>();
    private final SkinScreen parent;
    private SkinLibrary.SkinEntry skin;
    private final Set<String> selectedIds;
    private String previewLayerId;
    private int scroll;
    private String error;
    private String searchText = "";
    private int previewYaw = 150;
    private boolean rotatingPreview;
    private boolean rotatingCompositionPreview;
    private int compositionYaw = 150;
    private Path contextMenuPath;
    private int contextMenuX;
    private int contextMenuY;
    private Path pressedPath;
    private Path draggingPath;
    private Path dropFolder;
    private Path dropInsertTarget;
    private boolean dropBefore;
    private boolean dragging;
    private double dragStartX;
    private double dragStartY;
    private TextFieldWidget searchField;

    private record Row(Path path, int depth, int y) {
    }

    SkinLayerSelectionScreen(SkinScreen parent, SkinLibrary.SkinEntry skin) {
        super(Text.translatable("screen.multi-skin.skin.layers.title"));
        this.parent = parent;
        this.skin = skin;
        this.selectedIds = new HashSet<>(skin.layerIds());
        OPEN_LAYER_FOLDERS.removeIf(path -> !Files.isDirectory(path));
        OPEN_LAYER_FOLDERS.add(SkinLibrary.getRoot().toAbsolutePath().normalize());
    }

    @Override
    protected void init() {
        super.init();
        clearChildren();
        int treeLeft = 16;
        int treeWidth = width / 2 - 25;
        searchField = new TextFieldWidget(textRenderer, treeLeft, 29, treeWidth, 20,
                Text.translatable("screen.multi-skin.skin.layers.search"));
        searchField.setPlaceholder(Text.translatable("screen.multi-skin.skin.layers.search_placeholder"));
        searchField.setText(searchText);
        searchField.setChangedListener(value -> {
            searchText = value.trim();
            scroll = 0;
        });
        addDrawableChild(searchField);
        addDrawableChild(ButtonWidget.builder(Text.translatable("screen.multi-skin.skin_editor.save"),
                        button -> save())
                .dimensions(treeLeft, height - 31, Math.max(50, treeWidth / 2 - 3), 20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("screen.multi-skin.skin_editor.cancel"),
                        button -> close())
                .dimensions(treeLeft + treeWidth / 2 + 3, height - 31,
                        Math.max(50, treeWidth / 2 - 3), 20).build());
    }

    private List<Row> visibleRows() {
        List<Row> rows = new ArrayList<>();
        appendRows(SkinLibrary.getRoot(), 0, 60, rows);
        return rows;
    }

    private int appendRows(Path folder, int depth, int y, List<Row> rows) {
        for (Path path : SkinLibrary.getContents(folder)) {
            if (Files.isDirectory(path)) {
                if (!matchesSearch(path)) {
                    continue;
                }
                rows.add(new Row(path, depth, y));
                y += ROW_HEIGHT;
                if (isOpen(path)) {
                    y = appendRows(path, depth + 1, y, rows);
                }
            } else {
                SkinLibrary.SkinEntry layer = SkinLibrary.loadSkin(path);
                if (layer == null || !layer.layer() || !matchesSearch(layer.name())) {
                    continue;
                }
                rows.add(new Row(path, depth, y));
                y += ROW_HEIGHT;
            }
        }
        return y;
    }

    private boolean containsLayers(Path folder) {
        for (Path path : SkinLibrary.getContents(folder)) {
            if (Files.isDirectory(path) ? containsLayers(path)
                    : isLayer(path)) {
                return true;
            }
        }
        return false;
    }

    private boolean isLayer(Path path) {
        SkinLibrary.SkinEntry entry = SkinLibrary.loadSkin(path);
        return entry != null && entry.layer();
    }

    private boolean isOpen(Path path) {
        return OPEN_LAYER_FOLDERS.contains(path.toAbsolutePath().normalize())
                || !searchText.isBlank() && descendantMatches(path);
    }

    private boolean matchesSearch(Path path) {
        return searchText.isBlank() || descendantMatches(path);
    }

    private boolean matchesSearch(String name) {
        return searchText.isBlank() || name.toLowerCase(java.util.Locale.ROOT)
                .contains(searchText.toLowerCase(java.util.Locale.ROOT));
    }

    private boolean descendantMatches(Path folder) {
        for (Path path : SkinLibrary.getContents(folder)) {
            if (Files.isDirectory(path) ? descendantMatches(path)
                    : isLayer(path) && matchesSearch(SkinLibrary.loadSkin(path).name())) {
                return true;
            }
        }
        return false;
    }

    private void save() {
        List<SkinLibrary.SkinEntry> layers = SkinLibrary.getAllLayers();
        List<String> orderedIds = layers.stream().map(SkinLibrary.SkinEntry::layerId)
                .filter(selectedIds::contains).toList();
        List<SkinLibrary.SkinEntry> selectedLayers = layers.stream()
                .filter(layer -> selectedIds.contains(layer.layerId())).toList();
        SkinLibrary.SkinEntry baseSkin = skin;
        if (selectedLayers.isEmpty()) {
            saveSelection(baseSkin, orderedIds);
            return;
        }
        Thread.startVirtualThread(() -> {
            try {
                SkinImageSource.load(baseSkin.url());
                for (SkinLibrary.SkinEntry layer : selectedLayers) {
                    SkinImageSource.load(layer.url());
                }
                client.execute(() -> saveSelection(baseSkin, orderedIds));
            } catch (Exception exception) {
                client.execute(() -> showSaveError(exception));
            }
        });
    }

    private void saveSelection(SkinLibrary.SkinEntry baseSkin, List<String> orderedIds) {
        try {
            SkinLibrary.SkinEntry updated = SkinLibrary.setSkinLayers(baseSkin, orderedIds);
            parent.onSkinEdited(baseSkin, updated);
            skin = updated;
            client.setScreen(parent);
        } catch (IOException exception) {
            showSaveError(exception);
        }
    }

    private void showSaveError(Exception exception) {
        error = SkinManager.errorText(exception, "screen.multi-skin.skin.layers.save_error").getString();
        MultiSkinMod.LOGGER.error("Impossible d'enregistrer les layers du skin {}.", skin.name(), exception);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        int maxScroll = Math.max(0, visibleRows().size() - Math.max(1, (height - 94) / ROW_HEIGHT));
        int updated = Math.clamp(scroll - (int) Math.signum(verticalAmount) * 2, 0, maxScroll);
        if (updated != scroll) {
            scroll = updated;
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (contextMenuPath != null) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && handleContextMenuClick(mouseX, mouseY)) {
                return true;
            }
            contextMenuPath = null;
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && isInsideTree(mouseX, mouseY)) {
            Row row = rowAt(mouseY);
            contextMenuPath = row == null ? SkinLibrary.getRoot() : row.path();
            contextMenuX = (int) mouseX;
            contextMenuY = (int) mouseY;
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && isInsideCompositionPreview(mouseX, mouseY)) {
            rotatingCompositionPreview = true;
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && isInsideRightPreview(mouseX, mouseY)) {
            rotatingPreview = true;
            return true;
        }
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || mouseY < 58 || mouseX > width / 2 - 7) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        Row row = rowAt(mouseY);
        if (row == null) {
            return true;
        }
        pressedPath = row.path();
        dragStartX = mouseX;
        dragStartY = mouseY;
        dragging = false;
        dropFolder = null;
        dropInsertTarget = null;
        return true;
    }

    private Row rowAt(double mouseY) {
        for (Row row : visibleRows()) {
            int y = row.y() - scroll;
            if (mouseY >= y && mouseY < y + ROW_HEIGHT) {
                return row;
            }
        }
        return null;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (rotatingCompositionPreview && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            compositionYaw += (int) (deltaX * 0.5F);
            return true;
        }
        if (rotatingPreview && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            previewYaw += (int) (deltaX * 0.5F);
            return true;
        }
        if (pressedPath != null && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            if (!dragging && Math.pow(mouseX - dragStartX, 2) + Math.pow(mouseY - dragStartY, 2) >= 16) {
                dragging = true;
                draggingPath = pressedPath;
            }
            if (dragging) {
                updateDropTarget(mouseX, mouseY);
                return true;
            }
        }
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    private void updateDropTarget(double mouseX, double mouseY) {
        dropFolder = null;
        dropInsertTarget = null;
        if (mouseX > width / 2 - 7) {
            return;
        }
        Row row = rowAt(mouseY);
        if (row == null) {
            if (mouseY >= 58 && mouseY < height - 37) {
                dropFolder = SkinLibrary.getRoot();
            }
            return;
        }
        if (row.path().equals(draggingPath)) {
            return;
        }
        if (Files.isDirectory(row.path())) {
            dropFolder = row.path();
        } else {
            dropInsertTarget = row.path();
            dropBefore = mouseY < row.y() - scroll + ROW_HEIGHT / 2.0;
        }
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && rotatingCompositionPreview) {
            rotatingCompositionPreview = false;
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && rotatingPreview) {
            rotatingPreview = false;
            return true;
        }
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || pressedPath == null) {
            return super.mouseReleased(mouseX, mouseY, button);
        }
        if (dragging && draggingPath != null) {
            performDrop();
        } else if (Files.isDirectory(pressedPath)) {
            Path folder = pressedPath.toAbsolutePath().normalize();
            if (!OPEN_LAYER_FOLDERS.add(folder)) {
                OPEN_LAYER_FOLDERS.remove(folder);
            }
        } else {
            SkinLibrary.SkinEntry layer = SkinLibrary.loadSkin(pressedPath);
            if (layer != null && layer.layer()) {
                previewLayerId = layer.layerId();
                if (!selectedIds.add(layer.layerId())) {
                    selectedIds.remove(layer.layerId());
                }
            }
        }
        pressedPath = null;
        draggingPath = null;
        dragging = false;
        dropFolder = null;
        dropInsertTarget = null;
        return true;
    }

    private void performDrop() {
        try {
            if (dropFolder != null && Files.isDirectory(dropFolder)) {
                SkinLibrary.move(draggingPath, dropFolder);
                OPEN_LAYER_FOLDERS.add(dropFolder.toAbsolutePath().normalize());
                return;
            }
            if (dropInsertTarget != null) {
                if (dropBefore) {
                    SkinLibrary.moveBefore(draggingPath, dropInsertTarget);
                } else {
                    SkinLibrary.moveAfter(draggingPath, dropInsertTarget);
                }
            }
        } catch (Exception exception) {
            MultiSkinMod.LOGGER.error("Impossible de réorganiser la bibliothèque des layers.", exception);
            error = SkinManager.errorText(exception, "screen.multi-skin.skin.layers.save_error").getString();
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        int treeLeft = 16;
        int treeRight = width / 2 - 10;
        int treeTop = 55;
        int treeBottom = height - 37;
        context.fill(treeLeft - 4, treeTop, treeRight, treeBottom, 0xFF202020);
        context.fill(treeLeft - 4, 25, treeRight, treeTop, 0xFF303030);
        int previewLeft = width / 2 + 8;
        int previewRight = width - 14;
        int previewTop = 27;
        int previewBottom = previewTop + height - 67;
        context.fill(previewLeft, previewTop, previewRight, previewBottom, 0xFF202020);
        context.fill(previewLeft, previewTop, previewRight, previewTop + 20, 0xFF303030);
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, (treeLeft + treeRight) / 2, 10, 0xFFFFFFFF);

        context.enableScissor(treeLeft, treeTop, treeRight, treeBottom);
        for (Row row : visibleRows()) {
            int y = row.y() - scroll;
            if (y + ROW_HEIGHT < treeTop || y > treeBottom) {
                continue;
            }
            boolean directory = Files.isDirectory(row.path());
            SkinLibrary.SkinEntry layer = directory ? null : SkinLibrary.loadSkin(row.path());
            boolean selected = layer != null && selectedIds.contains(layer.layerId());
            boolean isDropFolder = dragging && row.path().equals(dropFolder);
            boolean hovered = mouseX >= treeLeft && mouseX < treeRight
                    && mouseY >= y && mouseY < y + ROW_HEIGHT;
            if (isDropFolder) {
                context.fill(treeLeft, y, treeRight, y + ROW_HEIGHT, 0xFF406040);
            } else if (selected) {
                context.fill(treeLeft, y, treeRight, y + ROW_HEIGHT, 0xFF365D3A);
            } else if (hovered) {
                context.fill(treeLeft, y, treeRight, y + ROW_HEIGHT, 0xFF303030);
            }
            if (dragging && row.path().equals(dropInsertTarget)) {
                int lineY = dropBefore ? y : y + ROW_HEIGHT - 2;
                context.fill(treeLeft, lineY, treeRight, lineY + 2, 0xFFFFFFFF);
            }
            int indent = row.depth() * 14;
            if (directory) {
                boolean open = isOpen(row.path());
                context.drawText(textRenderer, (open ? "▼ " : "▶ ") + "📁 "
                                + row.path().getFileName(), treeLeft + indent + 3, y + 7, 0xFFFFFFFF, false);
            } else if (layer != null) {
                Identifier thumbnail = SkinClient.getSkinThumbnail(layer.file(), layer.url());
                if (thumbnail != null) {
                    context.drawTexture(thumbnail, treeLeft + indent + 3, y + 2,
                            0, 0, 18, 18, 18, 18);
                }
                context.drawText(textRenderer, (selected ? "✓ " : "□ ") + layer.name(),
                        treeLeft + indent + 25, y + 7, 0xFFFFFFFF, false);
                if (SkinClient.isLayerActive(layer)) {
                    Text equipped = Text.translatable("screen.multi-skin.skin.equipped");
                    int badgeX = treeRight - textRenderer.getWidth(equipped) - 13;
                    context.fill(badgeX - 3, y + 3, treeRight - 4, y + 18, 0xFF3C8D50);
                    context.drawText(textRenderer, equipped, badgeX, y + 7, 0xFFFFFFFF, false);
                }
            }
        }
        context.disableScissor();
        drawPreviews(context);
        if (error != null) {
            context.drawText(textRenderer, textRenderer.trimToWidth(error, width - 32),
                    16, height - 48, 0xFFFF5555, false);
        }
        drawContextMenu(context, mouseX, mouseY);
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
    }

    private void drawPreviews(DrawContext context) {
        int left = width / 2 + 8;
        int right = width - 14;
        int top = 27;
        int contentHeight = height - 67;
        int panelWidth = right - left;
        context.drawCenteredTextWithShadow(textRenderer,
                Text.translatable("screen.multi-skin.skin.layers.composition_preview"),
                left + panelWidth / 2, top + 6, 0xFFFFFFFF);
        int previewHeight = Math.max(30, contentHeight / 2 - 10);
        int centerX = left + panelWidth / 2;
        List<SkinLibrary.SkinEntry> previewLayers = previewLayers();
        Identifier composed = SkinClient.getSkinPreviewTexture(skin.file(), skin.url(), previewLayers);
        if (composed != null) {
            SkinPreviewRenderer.draw(context, composed, skin.model(), centerX, top + 20,
                    panelWidth, previewHeight, skin.heightCm(), compositionYaw);
        }
        int lowerTop = top + 20 + previewHeight;
        context.drawCenteredTextWithShadow(textRenderer,
                Text.translatable("screen.multi-skin.skin.layers.layer_preview"),
                centerX, lowerTop + 1, 0xFFCCCCCC);
        SkinLibrary.SkinEntry layer = selectedLayer();
        if (layer != null) {
            Identifier texture = SkinClient.getSkinPreviewTexture(layer.file(), layer.url());
            if (texture != null) {
                SkinPreviewRenderer.draw(context, texture, skin.model(), centerX,
                        lowerTop + 12, panelWidth, Math.max(20, top + contentHeight - lowerTop - 12),
                        skin.heightCm(), previewYaw);
            }
        }
    }

    private SkinLibrary.SkinEntry selectedLayer() {
        if (previewLayerId != null) {
            SkinLibrary.SkinEntry previewLayer = SkinLibrary.getAllLayers().stream()
                    .filter(layer -> previewLayerId.equals(layer.layerId()))
                    .findFirst().orElse(null);
            if (previewLayer != null) {
                return previewLayer;
            }
        }
        return SkinLibrary.getAllLayers().stream()
                .filter(layer -> selectedIds.contains(layer.layerId()))
                .findFirst()
                .orElseGet(() -> SkinLibrary.getAllLayers().stream()
                        .filter(SkinClient::isLayerActive)
                        .findFirst().orElse(null));
    }

    private List<SkinLibrary.SkinEntry> previewLayers() {
        Set<String> previewIds = skin.clearActiveLayers()
                ? new HashSet<>()
                : new HashSet<>(SkinClient.getActiveLayers().stream()
                        .map(SkinLibrary.SkinEntry::layerId).toList());
        List<SkinLibrary.SkinEntry> layers = SkinLibrary.getAllLayers();
        for (SkinLibrary.SkinEntry layer : layers) {
            if (selectedIds.contains(layer.layerId())) {
                previewIds.removeAll(layer.blacklistedLayerIds());
                previewIds.add(layer.layerId());
            }
        }
        return layers.stream().filter(layer -> previewIds.contains(layer.layerId())).toList();
    }

    private boolean isInsideTree(double mouseX, double mouseY) {
        return mouseX >= 12 && mouseX < width / 2 - 10
                && mouseY >= 55 && mouseY < height - 37;
    }

    private boolean isInsideCompositionPreview(double mouseX, double mouseY) {
        int top = 27;
        int previewHeight = Math.max(30, (height - 67) / 2 - 10);
        return mouseX >= width / 2 + 8 && mouseX < width - 14
                && mouseY >= top + 20 && mouseY < top + 20 + previewHeight;
    }

    private boolean isInsideRightPreview(double mouseX, double mouseY) {
        return mouseX >= width / 2 + 8 && mouseX < width - 14
                && mouseY >= height / 2 && mouseY < height - 37;
    }

    private boolean handleContextMenuClick(double mouseX, double mouseY) {
        int[] bounds = contextMenuBounds();
        int menuX = bounds[0];
        int menuY = bounds[1];
        int rows = contextMenuRows();
        if (mouseX < menuX || mouseX >= menuX + 140
                || mouseY < menuY || mouseY >= menuY + rows * 22) {
            return false;
        }
        int option = (int) ((mouseY - menuY) / 22);
        Path target = contextMenuPath;
        contextMenuPath = null;
        try {
            if (Files.isDirectory(target)) {
                if (option == 0) {
                    client.setScreen(new SkinLayerEditorScreen(this, null, target));
                } else if (option == 1) {
                    client.setScreen(new SkinFolderEditorScreen(this, target));
                } else if (option == 2 && !target.equals(SkinLibrary.getRoot())) {
                    deleteLayerFolder(target);
                }
            } else {
                SkinLibrary.SkinEntry layer = SkinLibrary.loadSkin(target);
                if (layer != null && layer.layer()) {
                    if (option == 0) {
                        client.setScreen(new SkinLayerEditorScreen(this, layer, target.getParent()));
                    } else if (option == 1) {
                        deleteLayer(target);
                    }
                }
            }
        } catch (Exception exception) {
            MultiSkinMod.LOGGER.error("Impossible de modifier l'élément de layer {}.", target, exception);
            error = SkinManager.errorText(exception, "screen.multi-skin.skin.layers.save_error").getString();
        }
        return true;
    }

    private int contextMenuRows() {
        if (contextMenuPath == null) {
            return 0;
        }
        return Files.isDirectory(contextMenuPath)
                ? contextMenuPath.equals(SkinLibrary.getRoot()) ? 2 : 3
                : 2;
    }

    private int[] contextMenuBounds() {
        int rows = contextMenuRows();
        int x = Math.clamp(contextMenuX, 0, Math.max(0, width - 140));
        int y = Math.clamp(contextMenuY, 0, Math.max(0, height - rows * 22));
        return new int[]{x, y};
    }

    private void drawContextMenu(DrawContext context, int mouseX, int mouseY) {
        if (contextMenuPath == null) {
            return;
        }
        int[] bounds = contextMenuBounds();
        int x = bounds[0];
        int y = bounds[1];
        int rows = contextMenuRows();
        context.fill(x, y, x + 140, y + rows * 22, 0xFF202020);
        context.fill(x, y, x + 140, y + 1, 0xFFFFFFFF);
        context.fill(x, y + rows * 22 - 1, x + 140, y + rows * 22, 0xFFFFFFFF);
        context.fill(x, y, x + 1, y + rows * 22, 0xFFFFFFFF);
        context.fill(x + 139, y, x + 140, y + rows * 22, 0xFFFFFFFF);
        List<Text> options;
        if (Files.isDirectory(contextMenuPath)) {
            options = contextMenuPath.equals(SkinLibrary.getRoot())
                    ? List.of(Text.translatable("screen.multi-skin.skin.menu.new_layer"),
                            Text.translatable("screen.multi-skin.skin.menu.new_folder"))
                    : List.of(Text.translatable("screen.multi-skin.skin.menu.new_layer"),
                            Text.translatable("screen.multi-skin.skin.menu.new_folder"),
                            Text.translatable("screen.multi-skin.skin.menu.delete"));
        } else {
            options = List.of(Text.translatable("screen.multi-skin.skin.menu.edit"),
                    Text.translatable("screen.multi-skin.skin.menu.delete"));
        }
        for (int i = 0; i < options.size(); i++) {
            int rowY = y + i * 22;
            if (mouseX >= x && mouseX < x + 140 && mouseY >= rowY && mouseY < rowY + 22) {
                context.fill(x + 1, rowY, x + 139, rowY + 22, 0xFF505050);
            }
            context.enableScissor(x + 2, rowY, x + 138, rowY + 22);
            context.drawText(textRenderer, textRenderer.trimToWidth(options.get(i).getString(), 124),
                    x + 8, rowY + 7, 0xFFFFFFFF, false);
            context.disableScissor();
        }
    }

    private void deleteLayer(Path path) throws IOException {
        SkinLibrary.SkinEntry layer = SkinLibrary.loadSkin(path);
        if (layer != null) {
            SkinClient.removeThumbnail(path);
            SkinLibrary.delete(path);
            selectedIds.remove(layer.layerId());
            if (layer.layerId().equals(previewLayerId)) {
                previewLayerId = null;
            }
        }
    }

    private void deleteLayerFolder(Path folder) throws IOException {
        if (containsRegularSkin(folder)) {
            error = Text.translatable("screen.multi-skin.skin.layers.folder_has_skins").getString();
            return;
        }
        int elementCount = countFolderElements(folder);
        if (elementCount > 0) {
            client.setScreen(new LayerFolderDeleteConfirmationScreen(this, folder, elementCount));
            return;
        }
        confirmDeleteLayerFolder(folder);
    }

    private void confirmDeleteLayerFolder(Path folder) {
        try {
            if (containsRegularSkin(folder)) {
                error = Text.translatable("screen.multi-skin.skin.layers.folder_has_skins").getString();
                client.setScreen(this);
                return;
            }
            removeLayerThumbnails(folder);
            SkinLibrary.delete(folder);
            OPEN_LAYER_FOLDERS.removeIf(path -> path.startsWith(folder.toAbsolutePath().normalize()));
        } catch (IOException exception) {
            MultiSkinMod.LOGGER.error("Impossible de supprimer le dossier de layers {}.", folder, exception);
            error = SkinManager.errorText(exception, "screen.multi-skin.skin.layers.save_error").getString();
        }
        client.setScreen(this);
    }

    private int countFolderElements(Path folder) {
        int count = 0;
        for (Path path : SkinLibrary.getContents(folder)) {
            count++;
            if (Files.isDirectory(path)) {
                count += countFolderElements(path);
            }
        }
        return count;
    }

    private boolean containsRegularSkin(Path folder) {
        for (Path path : SkinLibrary.getContents(folder)) {
            if (Files.isDirectory(path) && containsRegularSkin(path)) {
                return true;
            }
            SkinLibrary.SkinEntry entry = Files.isDirectory(path) ? null : SkinLibrary.loadSkin(path);
            if (entry != null && !entry.layer()) {
                return true;
            }
        }
        return false;
    }

    private void removeLayerThumbnails(Path folder) {
        for (Path path : SkinLibrary.getContents(folder)) {
            if (Files.isDirectory(path)) {
                removeLayerThumbnails(path);
            } else {
                SkinLibrary.SkinEntry layer = SkinLibrary.loadSkin(path);
                if (layer != null && layer.layer()) {
                    SkinClient.removeThumbnail(path);
                    selectedIds.remove(layer.layerId());
                }
            }
        }
    }

    private static final class LayerFolderDeleteConfirmationScreen extends Screen {
        private final SkinLayerSelectionScreen parent;
        private final Path folder;
        private final int elementCount;

        private LayerFolderDeleteConfirmationScreen(SkinLayerSelectionScreen parent, Path folder, int elementCount) {
            super(Text.translatable("screen.multi-skin.skin.delete.title"));
            this.parent = parent;
            this.folder = folder;
            this.elementCount = elementCount;
        }

        @Override
        protected void init() {
            super.init();
            int centerX = width / 2;
            int buttonY = height / 2 + 35;
            addDrawableChild(ButtonWidget.builder(Text.translatable("screen.multi-skin.skin_editor.cancel"),
                            button -> client.setScreen(parent))
                    .dimensions(centerX - 105, buttonY, 100, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.translatable("screen.multi-skin.skin.menu.delete"),
                            button -> parent.confirmDeleteLayerFolder(folder))
                    .dimensions(centerX + 5, buttonY, 100, 20).build());
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY, float delta) {
            parent.render(context, mouseX, mouseY, delta);
            int boxWidth = 360;
            int boxHeight = 168;
            int left = (width - boxWidth) / 2;
            int top = (height - boxHeight) / 2;
            context.fill(left, top, left + boxWidth, top + boxHeight, 0xFF202020);
            context.fill(left, top, left + boxWidth, top + 2, 0xFFFFFFFF);
            context.fill(left, top + boxHeight - 2, left + boxWidth, top + boxHeight, 0xFFFFFFFF);
            context.fill(left, top, left + 2, top + boxHeight, 0xFFFFFFFF);
            context.fill(left + boxWidth - 2, top, left + boxWidth, top + boxHeight, 0xFFFFFFFF);

            Text title = Text.translatable("screen.multi-skin.skin.delete.question");
            context.drawText(textRenderer, title, (width - textRenderer.getWidth(title)) / 2,
                    top + 18, 0xFFFFFFFF, true);
            Text folderText = Text.translatable("screen.multi-skin.skin.delete.folder",
                    folder.getFileName().toString());
            context.drawText(textRenderer, folderText, (width - textRenderer.getWidth(folderText)) / 2,
                    top + 43, 0xFFCCCCCC, false);
            Text countText = Text.translatable(elementCount == 1
                    ? "screen.multi-skin.skin.delete.count.one"
                    : "screen.multi-skin.skin.delete.count.many", elementCount);
            context.drawText(textRenderer, countText, (width - textRenderer.getWidth(countText)) / 2,
                    top + 65, 0xFFFFAA00, false);
            Text warning = Text.translatable("screen.multi-skin.skin.delete.warning");
            int warningY = top + 85;
            for (var line : textRenderer.wrapLines(warning, boxWidth - 24)) {
                context.drawText(textRenderer, line,
                        (width - textRenderer.getWidth(line)) / 2, warningY, 0xFFFF5555, false);
                warningY += 10;
            }
            super.render(context, mouseX, mouseY, delta);
        }

        @Override
        public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        }

        @Override
        public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                MinecraftClient.getInstance().setScreen(parent);
                return true;
            }
            return super.keyPressed(keyCode, scanCode, modifiers);
        }

        @Override
        public boolean shouldPause() {
            return false;
        }
    }
}
