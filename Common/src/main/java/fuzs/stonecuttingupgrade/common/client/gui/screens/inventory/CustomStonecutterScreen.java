package fuzs.stonecuttingupgrade.common.client.gui.screens.inventory;

import fuzs.stonecuttingupgrade.common.StonecuttingUpgrade;
import fuzs.stonecuttingupgrade.common.config.ClientConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.components.inventory.IconRadioButton;
import net.minecraft.client.gui.components.inventory.SlotGroup;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.layouts.Layout;
import net.minecraft.client.gui.narration.GroupNarration;
import net.minecraft.client.gui.screens.inventory.StonecutterScreen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.SelectableRecipe;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import org.jspecify.annotations.Nullable;

/**
 * @see net.minecraft.client.gui.screens.inventory.StonecutterScreen
 */
public class CustomStonecutterScreen extends StonecutterScreen {
    public static final Identifier TEXTURE_LOCATION = StonecuttingUpgrade.id("textures/gui/container/stonecutter.png");
    /**
     * @see StonecutterScreen#RECIPE_BUTTON_SPRITES
     */
    public static final WidgetSprites RECIPE_BUTTON_SPRITES = new WidgetSprites(
            Identifier.withDefaultNamespace("container/stonecutter/recipe_selected"),
            Identifier.withDefaultNamespace("container/stonecutter/recipe"),
            Identifier.withDefaultNamespace("container/stonecutter/recipe_selected"),
            Identifier.withDefaultNamespace("container/stonecutter/recipe_highlighted"));
    /**
     * @see StonecutterScreen#SCROLLER_SPRITE
     */
    public static final Identifier SCROLLER_SPRITE = Identifier.withDefaultNamespace("container/stonecutter/scroller");
    /**
     * @see StonecutterScreen#SCROLLER_DISABLED_SPRITE
     */
    public static final Identifier SCROLLER_DISABLED_SPRITE = Identifier.withDefaultNamespace(
            "container/stonecutter/scroller_disabled");
    /**
     * @see StonecutterScreen#RECIPES_COLUMNS
     */
    public static final int RECIPES_COLUMNS = 7;
    /**
     * @see StonecutterScreen#RECIPES_ROWS
     */
    public static final int RECIPES_ROWS = 3;
    /**
     * @see StonecutterScreen#RECIPES_IMAGE_SIZE_WIDTH
     */
    public static final int RECIPES_IMAGE_SIZE_WIDTH = 16;
    /**
     * @see StonecutterScreen#RECIPES_IMAGE_SIZE_HEIGHT
     */
    public static final int RECIPES_IMAGE_SIZE_HEIGHT = 18;

    private static ItemStack lastRecipeInput = ItemStack.EMPTY;
    private static ItemStack lastRecipeOutput = ItemStack.EMPTY;

    public CustomStonecutterScreen(StonecutterMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.setSlotPosition(StonecutterMenu.INPUT_SLOT, 13, 19);
        this.setSlotPosition(StonecutterMenu.RESULT_SLOT, 13, 49);
    }

    private void setSlotPosition(int index, int x, int y) {
        Slot slot = this.getMenu().getSlot(index);
        slot.x = x;
        slot.y = y;
    }

    @Override
    protected void repositionElements() {
        this.leftPos = (this.width - this.imageWidth) / 2;
        this.topPos = (this.height - this.imageHeight) / 2;
        this.updateSlotWidgets();
        if (this.recipeArea != null) {
            this.recipeArea.setPosition(this.leftPos + 40, this.topPos + 15);
            this.recipeArea.arrangeElements();
        }
    }

    @Override
    public void initButtons() {
        if (this.recipeArea != null) {
            this.recipeArea.visitWidgets(this::removeWidget);
        }

        GridLayout layout = new GridLayout();
        GridLayout.RowHelper rowHelper = layout.createRowHelper(RECIPES_COLUMNS);
        if (this.getMenu().hasInputItem()) {
            this.updateLastRecipe();

            ContextMap contextMap = SlotDisplayContext.fromLevel(this.minecraft.level);
            SelectableRecipe.SingleInputSet<StonecutterRecipe> visibleRecipes = this.getMenu().getVisibleRecipes();
            for (int index = 0; index < visibleRecipes.size(); index++) {
                int currentIndex = index;
                ItemStack itemStack = visibleRecipes.entries()
                        .get(index)
                        .recipe()
                        .optionDisplay()
                        .resolveForFirstStack(contextMap);
                IconRadioButton recipeButton = new IconRadioButton(RECIPES_IMAGE_SIZE_WIDTH,
                        RECIPES_IMAGE_SIZE_HEIGHT,
                        itemStack.getHoverName(),
                        RECIPE_BUTTON_SPRITES,
                        new IconRadioButton.ItemIcon(itemStack),
                        SoundEvents.UI_STONECUTTER_SELECT_RECIPE,
                        (Button button) -> {
                            if (this.selectRecipe(currentIndex)) {
                                lastRecipeOutput = itemStack.copyWithCount(1);
                            }
                        },
                        defaultNarration -> Component.translatable("narration.recipe", defaultNarration.get()),
                        () -> Tooltip.createForItem(getTooltipFromItem(this.minecraft, itemStack), itemStack),
                        () -> this.getMenu().getSelectedRecipeIndex() == currentIndex);
                rowHelper.addChild(recipeButton);
                if (StonecuttingUpgrade.CONFIG.get(ClientConfig.class).rememberLastRecipe) {
                    if (ItemStack.isSameItemSameComponents(itemStack, lastRecipeOutput)
                            && this.getMenu().getSelectedRecipeIndex() != currentIndex) {
                        // When the recipe input update, this runs immediately, before the server is notified and has a chance to refresh the recipes for the new input.
                        // So this must run deferred, so the server has the correct recipes set up already which can then be selected.
                        this.minecraft.schedule(() -> this.selectRecipe(currentIndex));
                    }
                }
            }
        }

        this.recipeArea = this.createScrollableLayout(layout);
    }

    private void updateLastRecipe() {
        if (!StonecuttingUpgrade.CONFIG.get(ClientConfig.class).rememberLastRecipe) {
            lastRecipeInput = ItemStack.EMPTY;
            lastRecipeOutput = ItemStack.EMPTY;
            return;
        }

        ItemStack item = this.getMenu().getSlot(StonecutterMenu.INPUT_SLOT).getItem();
        if (!this.matchesRecipeInput(item)) {
            lastRecipeInput = item.copyWithCount(1);
            lastRecipeOutput = ItemStack.EMPTY;
        }
    }

    private boolean selectRecipe(int index) {
        if (this.getMenu().clickMenuButton(this.minecraft.player, index)) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.getMenu().containerId, index);
            return true;
        } else {
            return false;
        }
    }

    /**
     * @see net.minecraft.client.gui.screens.Screen#extractBackground(net.minecraft.client.gui.GuiGraphicsExtractor)
     */
    @Override
    public void extractBackground(GuiGraphicsExtractor guiGraphics) {
        this.extractTransparentBackground(guiGraphics);
        this.minecraft.gui.hud.extractDeferredSubtitles();
        guiGraphics.blit(GuiPipeline.TEXTURED,
                TEXTURE_LOCATION,
                this.leftPos,
                this.topPos,
                0.0F,
                0.0F,
                this.imageWidth,
                this.imageHeight,
                256,
                256);
    }

    /**
     * @see StonecutterScreen#createScrollableLayout(Layout)
     */
    @Override
    public ScrollableLayout createScrollableLayout(Layout layout) {
        ScrollableLayout scrollableLayout = new ScrollableLayout(this.minecraft,
                layout,
                RECIPES_ROWS * RECIPES_IMAGE_SIZE_HEIGHT,
                new AbstractScrollArea.ScrollbarSettings(SCROLLER_SPRITE,
                        SCROLLER_DISABLED_SPRITE,
                        null,
                        12,
                        15,
                        18,
                        false),
                3,
                ScrollableLayout.ReserveStrategy.RIGHT,
                GroupNarration.grid(RECIPES_COLUMNS, "narration.group_navigation.usage.recipe"));
        scrollableLayout.setPosition(this.leftPos + 40, this.topPos + 15);
        scrollableLayout.setMinWidth(RECIPES_COLUMNS * RECIPES_IMAGE_SIZE_WIDTH);
        scrollableLayout.setMinHeight(RECIPES_ROWS * RECIPES_IMAGE_SIZE_HEIGHT);
        scrollableLayout.arrangeElements();
        scrollableLayout.visitWidgets(this::addRenderableWidget);
        scrollableLayout.setTabGroup(7);
        scrollableLayout.allowTabNavigationInside(false);
        return scrollableLayout;
    }

    @Override
    public boolean keyPressed(KeyEvent keyEvent) {
        if (this.minecraft.options.keyRepeatRecipeOrTrade.matches(keyEvent) && !this.isInputCaptured()
                && this.tryRefillInput(keyEvent)) {
            return true;
        }

        return super.keyPressed(keyEvent);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent mouseButtonEvent, boolean doubleClick) {
        if (this.minecraft.options.keyRepeatRecipeOrTrade.matchesMouse(mouseButtonEvent) && this.tryRefillInput(
                mouseButtonEvent)) {
            return true;
        }

        return super.mouseClicked(mouseButtonEvent, doubleClick);
    }

    private boolean tryRefillInput(InputWithModifiers input) {
        if (!StonecuttingUpgrade.CONFIG.get(ClientConfig.class).quickMoveLastRecipeInput || lastRecipeInput.isEmpty()) {
            return false;
        }

        if (this.refillRecipeInputs(input)) {
            AbstractWidget.playButtonClickSound(this.minecraft.getSoundManager());
            return true;
        }

        return false;
    }

    private boolean refillRecipeInputs(InputWithModifiers input) {
        boolean hasMovedItems = false;
        Slot inputSlot = this.getMenu().getSlot(StonecutterMenu.INPUT_SLOT);
        if (inputSlot.getItem().getCount() < inputSlot.getMaxStackSize(inputSlot.getItem())) {
            boolean moveAllItems = StonecuttingUpgrade.CONFIG.get(ClientConfig.class).quickMoveAllItems.test(input);
            if (this.matchesRecipeInput(this.getMenu().getCarried())) {
                hasMovedItems = true;
                this.refillSlotFromCarried(inputSlot, moveAllItems);
                if (!moveAllItems || inputSlot.getItem().getCount() >= inputSlot.getMaxStackSize(inputSlot.getItem())) {
                    return true;
                }
            }

            int size = this.getMenu().slots.size();
            for (int i = 0; i < size; i++) {
                Slot slot = this.getMenu().slots.get(i);
                if (slot.hasItem() && slot.getSection() == Slot.Section.INVENTORY) {
                    if (this.matchesRecipeInput(slot.getItem())) {
                        hasMovedItems = true;
                        this.refillSlotFromInventory(slot, inputSlot, moveAllItems);
                        if (!moveAllItems
                                || inputSlot.getItem().getCount() >= inputSlot.getMaxStackSize(inputSlot.getItem())) {
                            return true;
                        }
                    }
                }
            }
        }

        return hasMovedItems;
    }

    private boolean matchesRecipeInput(ItemStack item) {
        return ItemStack.isSameItemSameComponents(item, lastRecipeInput);
    }

    private void refillSlotFromCarried(Slot inputSlot, boolean moveAllItems) {
        int buttonNum = moveAllItems ? AbstractContainerMenu.CONTAINER_CLICK_PRIMARY :
                AbstractContainerMenu.CONTAINER_CLICK_SECONDARY;
        this.slotClicked(this.getSlotWidget(inputSlot), inputSlot.index, buttonNum, ContainerInput.PICKUP);
    }

    private void refillSlotFromInventory(Slot inventorySlot, Slot inputSlot, boolean moveAllItems) {
        this.slotClicked(this.getSlotWidget(inventorySlot),
                inventorySlot.index,
                AbstractContainerMenu.CONTAINER_CLICK_PRIMARY,
                ContainerInput.PICKUP);
        int buttonNum = moveAllItems ? AbstractContainerMenu.CONTAINER_CLICK_PRIMARY :
                AbstractContainerMenu.CONTAINER_CLICK_SECONDARY;
        this.slotClicked(this.getSlotWidget(inputSlot), inputSlot.index, buttonNum, ContainerInput.PICKUP);
        this.slotClicked(this.getSlotWidget(inventorySlot),
                inventorySlot.index,
                AbstractContainerMenu.CONTAINER_CLICK_PRIMARY,
                ContainerInput.PICKUP);
    }

    private @Nullable SlotWidget getSlotWidget(Slot slot) {
        for (GuiEventListener child : this.children()) {
            if (child instanceof SlotGroup slotGroup) {
                for (SlotWidget slotWidget : slotGroup.children()) {
                    if (slotWidget.slot() == slot) {
                        return slotWidget;
                    }
                }
            }
        }

        return null;
    }
}
