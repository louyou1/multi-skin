package net.multiskin.skin.screen;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.multiskin.MultiSkinMod;
import net.multiskin.skin.SkinClient;
import net.multiskin.skin.SkinImageSource;
import net.multiskin.skin.SkinManager;
import net.multiskin.skin.fastchoose.SkinPreviewRenderer;

final class SkinLayerEditorScreen extends Screen {
    private final Screen parent;
    private final SkinLibrary.SkinEntry editing;
    private final Path folder;
    private TextFieldWidget nameField;
    private TextFieldWidget sourceField;
    private String selectedPath;
    private String error;
    private final Set<String> blacklistedLayerIds = new HashSet<>();
    private float yaw = 150.0F;
    private boolean rotating;

    SkinLayerEditorScreen(Screen parent, SkinLibrary.SkinEntry editing, Path folder) {
        super(Text.translatable(editing == null
                ? "screen.multi-skin.layer_editor.new_title"
                : "screen.multi-skin.layer_editor.edit_title"));
        this.parent = parent;
        this.editing = editing;
        this.folder = folder;
        if (editing != null) {
            blacklistedLayerIds.addAll(editing.blacklistedLayerIds());
        }
    }

    @Override
    protected void init() {
        super.init();
        int left = formLeft();
        int fieldWidth = formFieldWidth();
        int top = formTop();
        nameField = new TextFieldWidget(textRenderer, left, top + 32, fieldWidth, 20,
                Text.translatable("screen.multi-skin.skin_editor.name"));
        nameField.setMaxLength(64);
        nameField.setText(editing == null ? "" : editing.name());
        addDrawableChild(nameField);

        ButtonWidget browseButton = ButtonWidget.builder(Text.literal("📁"), button -> openPicker())
                .dimensions(left - 25, top + 72, 20, 20)
                .build();
        browseButton.setTooltip(net.minecraft.client.gui.tooltip.Tooltip.of(
                Text.translatable("screen.multi-skin.skin_editor.browse")));
        addDrawableChild(browseButton);
        sourceField = new TextFieldWidget(textRenderer, left, top + 72, fieldWidth, 20,
                Text.translatable("screen.multi-skin.skin_editor.url"));
        sourceField.setMaxLength(2048);
        sourceField.setText(selectedPath != null ? selectedPath : editing == null ? "" : editing.url());
        addDrawableChild(sourceField);
        addDrawableChild(ButtonWidget.builder(Text.translatable("screen.multi-skin.layer_editor.blacklist"),
                        button -> client.setScreen(new LayerBlacklistScreen(this, editing, blacklistedLayerIds,
                                selectedIds -> {
                                    blacklistedLayerIds.clear();
                                    blacklistedLayerIds.addAll(selectedIds);
                                })))
                .dimensions(left, top + 112, fieldWidth, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("screen.multi-skin.skin_editor.save"),
                        button -> save())
                .dimensions(left, top + 188, 85, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("screen.multi-skin.skin_editor.cancel"),
                        button -> close())
                .dimensions(left + 95, top + 188, 85, 20).build());
    }

    private int formLeft() {
        return Math.max(28, width / 2 - 210);
    }

    private int formFieldWidth() {
        return Math.max(100, Math.min(190, width / 2 - formLeft() - 30));
    }

    private int formTop() {
        return Math.max(12, (height - 240) / 2);
    }

    private int previewLeft() {
        return Math.round(width * 0.59F);
    }

    private int previewWidth() {
        return Math.max(1, Math.min(width - previewLeft() - 15, Math.round(width * 0.36F)));
    }

    private void openPicker() {
        Path startingPath = MinecraftClient.getInstance().runDirectory.toPath();
        String source = sourceField.getText().trim();
        if (!source.isEmpty() && !SkinImageSource.isRemote(source)) {
            try {
                startingPath = Path.of(source);
            } catch (RuntimeException e) {
                error = Text.translatable("screen.multi-skin.skin_editor.browse_invalid_path").getString();
            }
        }
        client.setScreen(new SkinFilePickerScreen(this, startingPath, path -> {
            selectedPath = path.toAbsolutePath().normalize().toString();
            if (sourceField != null) {
                sourceField.setText(selectedPath);
            }
        }));
    }

    private void save() {
        String name = nameField.getText().trim();
        String source = sourceField.getText().trim();
        if (name.isEmpty() || source.isEmpty()) {
            error = Text.translatable("screen.multi-skin.skin_editor.required_fields").getString();
            return;
        }
        String storedSource;
        try {
            storedSource = SkinImageSource.normalizeForStorage(source);
        } catch (Exception e) {
            error = SkinManager.errorText(e, "screen.multi-skin.layer_editor.save_error").getString();
            return;
        }
        String finalStoredSource = storedSource;
        MinecraftClient minecraft = MinecraftClient.getInstance();
        Thread.startVirtualThread(() -> {
            try {
                SkinImageSource.load(source);
                minecraft.execute(() -> {
                    try {
                        SkinLibrary.SkinEntry updatedLayer;
                        if (editing == null) {
                            updatedLayer = SkinLibrary.saveLayer(
                                    folder, name, finalStoredSource, List.copyOf(blacklistedLayerIds));
                        } else {
                            SkinClient.removeThumbnail(editing.file());
                            updatedLayer = SkinLibrary.updateLayer(
                                    editing, name, finalStoredSource, List.copyOf(blacklistedLayerIds));
                        }
                        if (parent instanceof SkinScreen skinScreen) {
                            skinScreen.onLayerSaved(updatedLayer);
                        }
                        minecraft.setScreen(parent);
                    } catch (Exception e) {
                        error = SkinManager.errorText(e, "screen.multi-skin.layer_editor.save_error").getString();
                    }
                });
            } catch (Exception e) {
                minecraft.execute(() -> error = SkinManager.errorText(
                        e, "screen.multi-skin.layer_editor.save_error").getString());
                MultiSkinMod.LOGGER.warn("Impossible d'enregistrer le layer « {} ».", name, e);
            }
        });
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && isInsidePreview(mouseX, mouseY)) {
            rotating = true;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (rotating && button == 0) {
            yaw += (float) deltaX * 0.5F;
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && rotating) {
            rotating = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private boolean isInsidePreview(double mouseX, double mouseY) {
        return mouseX >= previewLeft() + 4 && mouseX <= previewLeft() + previewWidth() - 4
                && mouseY >= 48 && mouseY <= height - 38;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        super.render(context, mouseX, mouseY, delta);
        int left = formLeft();
        int top = formTop();
        context.drawCenteredTextWithShadow(textRenderer, title, left + formFieldWidth() / 2, top, 0xFFFFFFFF);
        context.drawText(textRenderer, Text.translatable("screen.multi-skin.skin_editor.name"),
                left, top + 18, 0xFFFFFFFF, true);
        context.drawText(textRenderer, Text.translatable("screen.multi-skin.skin_editor.url"),
                left, top + 58, 0xFFFFFFFF, true);

        int panelLeft = previewLeft();
        int panelTop = 28;
        int panelWidth = previewWidth();
        int panelHeight = height - 66;
        context.fill(panelLeft, panelTop, panelLeft + panelWidth, panelTop + panelHeight, 0xFF202020);
        context.fill(panelLeft, panelTop, panelLeft + panelWidth, panelTop + 22, 0xFF303030);
        context.drawCenteredTextWithShadow(textRenderer,
                Text.translatable("screen.multi-skin.layer_editor.preview"),
                panelLeft + panelWidth / 2, panelTop + 7, 0xFFFFFFFF);
        String source = sourceField == null ? "" : sourceField.getText().trim();
        if (!source.isEmpty()) {
            Path previewKey = editing == null
                    ? SkinLibrary.getRoot().resolve(".layer-editor-preview")
                    : editing.file();
            var texture = SkinClient.getSkinPreviewTexture(previewKey, source, java.util.List.of());
            if (texture != null) {
                SkinPreviewRenderer.draw(context, texture, "steve", panelLeft + panelWidth / 2,
                        panelTop + 22, panelWidth, panelHeight - 22, 180, yaw);
            }
        }
        if (error != null) {
            context.drawText(textRenderer, textRenderer.trimToWidth(error, width / 2 - left - 12),
                    left, top + 216, 0xFFFF5555, false);
        }
    }

    @Override
    public void filesDragged(java.util.List<Path> paths) {
        if (paths.size() != 1 || !Files.isRegularFile(paths.getFirst())) {
            error = Text.translatable("screen.multi-skin.skin_editor.browse_invalid_path").getString();
            return;
        }
        selectedPath = paths.getFirst().toAbsolutePath().normalize().toString();
        if (sourceField != null) {
            sourceField.setText(selectedPath);
        }
    }

    private static final class LayerBlacklistScreen extends Screen {
        private final SkinLayerEditorScreen parent;
        private final SkinLibrary.SkinEntry editing;
        private final Set<String> selectedIds;
        private final Consumer<Set<String>> onSave;
        private int scroll;

        private LayerBlacklistScreen(SkinLayerEditorScreen parent, SkinLibrary.SkinEntry editing,
                                     Set<String> selectedIds, Consumer<Set<String>> onSave) {
            super(Text.translatable("screen.multi-skin.layer_editor.blacklist.title"));
            this.parent = parent;
            this.editing = editing;
            this.selectedIds = new HashSet<>(selectedIds);
            this.onSave = onSave;
        }

        @Override
        protected void init() {
            super.init();
            int buttonWidth = Math.max(100, Math.min(150, width / 3));
            int buttonY = height - 31;
            addDrawableChild(ButtonWidget.builder(Text.translatable("screen.multi-skin.skin_editor.save"), button -> {
                        onSave.accept(Set.copyOf(selectedIds));
                        client.setScreen(parent);
                    }).dimensions(width / 2 - buttonWidth - 4, buttonY, buttonWidth, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.translatable("screen.multi-skin.skin_editor.cancel"),
                            button -> client.setScreen(parent))
                    .dimensions(width / 2 + 4, buttonY, buttonWidth, 20).build());
        }

        private List<SkinLibrary.SkinEntry> availableLayers() {
            return SkinLibrary.getAllLayers().stream()
                    .filter(layer -> editing == null || !layer.layerId().equals(editing.layerId()))
                    .toList();
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY, float delta) {
            context.fill(0, 0, width, height, 0xFF101010);
            super.render(context, mouseX, mouseY, delta);
            Text description = Text.translatable("screen.multi-skin.layer_editor.blacklist.description");
            context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 12, 0xFFFFFFFF);
            context.drawCenteredTextWithShadow(textRenderer, description, width / 2, 29, 0xFFCCCCCC);
            int left = 20;
            int right = width - 20;
            int top = 52;
            int bottom = height - 38;
            context.enableScissor(left, top, right, bottom);
            List<SkinLibrary.SkinEntry> layers = availableLayers();
            for (int i = 0; i < layers.size(); i++) {
                int y = top + i * 24 - scroll;
                if (y + 22 < top || y >= bottom) {
                    continue;
                }
                SkinLibrary.SkinEntry layer = layers.get(i);
                boolean selected = selectedIds.contains(layer.layerId());
                if (mouseX >= left && mouseX < right && mouseY >= y && mouseY < y + 22) {
                    context.fill(left, y, right, y + 22, 0xFF303030);
                }
                Text label = Text.literal((selected ? "✓  " : "□  ") + layer.name());
                context.drawText(textRenderer, textRenderer.trimToWidth(label.getString(), right - left - 12),
                        left + 6, y + 7, selected ? 0xFFFF7777 : 0xFFFFFFFF, false);
            }
            context.disableScissor();
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button == 0 && mouseY >= 52 && mouseY < height - 38
                    && mouseX >= 20 && mouseX < width - 20) {
                int index = ((int) mouseY - 52 + scroll) / 24;
                List<SkinLibrary.SkinEntry> layers = availableLayers();
                if (index >= 0 && index < layers.size()) {
                    String id = layers.get(index).layerId();
                    if (!selectedIds.add(id)) {
                        selectedIds.remove(id);
                    }
                    return true;
                }
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY,
                                     double horizontalAmount, double verticalAmount) {
            int visibleRows = Math.max(1, (height - 90) / 24);
            int maxScroll = Math.max(0, availableLayers().size() * 24 - visibleRows * 24);
            scroll = Math.clamp(scroll - (int) Math.signum(verticalAmount) * 48, 0, maxScroll);
            return true;
        }

        @Override
        public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        }
    }
}
