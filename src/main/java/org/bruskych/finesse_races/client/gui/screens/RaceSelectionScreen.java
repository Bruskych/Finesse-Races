package org.bruskych.finesse_races.client.gui.screens;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

import org.bruskych.finesse_races.client.gui.FRColors;
import org.bruskych.finesse_races.client.gui.widgets.*;
import org.bruskych.finesse_races.common.items.RaceOrbItem;
import org.bruskych.finesse_races.common.network.FRNetwork;
import org.bruskych.finesse_races.common.network.RaceSelectionC2SPacket;
import org.bruskych.finesse_races.gameplay.abilities.core.RaceAbility;
import org.bruskych.finesse_races.gameplay.races.core.AbstractRace;
import org.bruskych.finesse_races.gameplay.races.core.RaceManager;
import org.bruskych.finesse_races.core.FinesseRaces;
import org.bruskych.finesse_races.gameplay.traits.core.RaceTrait;
import org.bruskych.remedy_core.client.gui.widgets.NineSliceButton;
import org.bruskych.remedy_core.client.gui.widgets.PanelWidget;

import org.jetbrains.annotations.NotNull;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class RaceSelectionScreen extends Screen {

    private static final ResourceLocation TEXTURE_BACK = ResourceLocation.fromNamespaceAndPath(
            FinesseRaces.MOD_ID, "textures/gui/background.png"
    );
    private static final ResourceLocation TEXTURE_BUTT = ResourceLocation.fromNamespaceAndPath(
            FinesseRaces.MOD_ID, "textures/gui/buttons.png"
    );
    private static final ResourceLocation TEXTURE_WIDG = ResourceLocation.fromNamespaceAndPath(
            FinesseRaces.MOD_ID, "textures/gui/widgets.png"
    );

    // For Scroll
    private int globalLeftBtnX;
    private int globalRightBtnX;
    private int globalNavBtnSize;

    private static final int PANEL_GAP = 7;
    private static final int CORNER_SIZE = 8;
    private static final int CENTER_SIZE = 1;

    private int panelWidth;
    private int panelHeight;

    private PanelWidget leftPanel;
    private PanelWidget centerPanel;
    private PanelWidget rightPanel;

    int btnSize = 12;
    int margin = 8;

    private DotPaginationWidget paginationWidget;
    private final List<AbilityCardWidget> activeAbilityCards = new ArrayList<>();
    private final List<TraitPlateWidget> activeTraitPlates = new ArrayList<>();
    private List<AbstractRace> availableRaces;
    private int currentRaceIndex = 0;

    private int leftPageIndex = 0;
    private int centerPageIndex = 0;

    private ImageButton centerPrevBtn, centerNextBtn;

    /**
     * Constructor: sets the title of the screen
     */
    public RaceSelectionScreen() {
        super(Component.translatable("gui.finesse_races.gui"));
    }

    /**
     * Called when the screen opens or resizes to initialize widgets and layouts
     */
    @Override
    protected void init() {
        super.init();

        this.availableRaces = RaceManager
                .getAllRaces()
                .stream()
                .sorted(Comparator.comparingInt(AbstractRace::getDisplayOrder))
                .toList();

        int navBtnSize = 20;
        int maxPanelWidth = 170;
        int maxPanelHeight = 250;
        int sideNavMargin = 10;

        int reservedSideSpace = (navBtnSize + sideNavMargin) * 2 + 20;
        int availableWidth = this.width - reservedSideSpace;

        this.panelWidth = Math.max(110, Math.min(maxPanelWidth, (availableWidth - (PANEL_GAP * 2)) / 3));
        this.panelHeight = Math.max(150, Math.min(maxPanelHeight, this.height - 85));

        int totalWidth = (this.panelWidth * 3) + (PANEL_GAP * 2);
        int startX = (this.width - totalWidth) / 2;
        int startY = (this.height - this.panelHeight) / 2 - 15;

        leftPanel = new PanelWidget(
                TEXTURE_BACK, startX, startY,
                this.panelWidth, this.panelHeight,
                0, 0,
                CORNER_SIZE, CENTER_SIZE
        );

        centerPanel = new PanelWidget(
                TEXTURE_BACK, startX + this.panelWidth + PANEL_GAP, startY,
                this.panelWidth, this.panelHeight,
                0, 17,
                CORNER_SIZE, CENTER_SIZE
        );

        rightPanel = new PanelWidget(
                TEXTURE_BACK, startX + (this.panelWidth + PANEL_GAP) * 2, startY,
                this.panelWidth, this.panelHeight,
                0, 34,
                CORNER_SIZE, CENTER_SIZE
        );

        int navBtnY = startY + (this.panelHeight / 2) - (navBtnSize / 2);

        // For the scrolling area (coordinates and size)
        this.globalNavBtnSize = navBtnSize;
        this.globalLeftBtnX = startX - navBtnSize - sideNavMargin;
        this.globalRightBtnX = startX + totalWidth + sideNavMargin;

        // Global previous race button (Left side) "<<<"
        this.addRenderableWidget(new ImageButton(
                this.globalLeftBtnX, navBtnY, navBtnSize, navBtnSize,
                216, 0, navBtnSize, TEXTURE_BUTT, 256, 256,
                btn -> switchRace(-1)
        ));

        // Global next race button (Right side) ">>>"
        this.addRenderableWidget(new ImageButton(
                this.globalRightBtnX, navBtnY, navBtnSize, navBtnSize,
                236, 0, navBtnSize, TEXTURE_BUTT, 256, 256,
                btn -> switchRace(1)
        ));

        // Create Pagination
        int dotWidth = 12;
        int dotHeight = 8;
        int dotSpacing = 4;
        int paginationY = startY + this.panelHeight + margin;

        this.paginationWidget = new DotPaginationWidget(
                startX, paginationY, totalWidth,
                availableRaces.size(), currentRaceIndex,
                dotWidth, dotHeight, dotSpacing, 24, 0,
                256, 256, TEXTURE_BUTT,
                selectedRaceIndex -> {
                    this.currentRaceIndex = selectedRaceIndex;
                    this.leftPageIndex = 0;
                    updatePanelButtons();
                    this.paginationWidget.setCurrentPage(this.currentRaceIndex);
                }
        );
        this.addRenderableWidget(paginationWidget);

        // BUTTON TEXT -> SELECT + CLOSE
        Component confirmText = Component.translatable("gui.finesse_races.button.choose_race");
        Component closeText = Component.translatable("gui.finesse_races.button.close");

        // Buttons of the same size
        int maxTextWidth = Math.max(this.font.width(confirmText), this.font.width(closeText));
        int btnWidth = Math.max(120, maxTextWidth + 20);
        int buttonHeight = 20;
        int buttonGap = 10;
        int bottomY = paginationWidget.getY() + paginationWidget.getHeight() + margin;

        if (canCloseScreen()) {
            // 2 BUTTONS - SELECT + CLOSE

            int totalBtnsWidth = (btnWidth * 2) + buttonGap;
            int groupStartX = startX + (totalWidth - totalBtnsWidth) / 2;

            // CLOSE - LEFT
            this.addRenderableWidget(NineSliceButton.builder(closeText, TEXTURE_BUTT, btn -> this.onClose())
                    .bounds(groupStartX, bottomY, btnWidth, buttonHeight)
                    .sliceParams(9, 2).uv(196, 0)
                    .textColors(FRColors.WHITE, FRColors.INACTIVE_GRAY)
                    .build());

            // SELECT - RIGHT
            this.addRenderableWidget(NineSliceButton.builder(
                            confirmText, TEXTURE_BUTT, btn -> {
                                if (!availableRaces.isEmpty()) {
                                    AbstractRace selectedRace = availableRaces.get(currentRaceIndex);
                                    FRNetwork.sendToServer(new RaceSelectionC2SPacket(selectedRace.getId()));
                                    this.onClose();
                                }
                            })
                    .bounds(groupStartX + btnWidth + buttonGap, bottomY, btnWidth, buttonHeight)
                    .sliceParams(9, 2).uv(196, 0)
                    .textColors(FRColors.WHITE, FRColors.INACTIVE_GRAY)
                    .build());
        } else {
            // 1 BUTTON - SELECT
            int singleStartX = startX + (totalWidth - btnWidth) / 2;
            this.addRenderableWidget(NineSliceButton.builder(
                            confirmText, TEXTURE_BUTT, btn -> {
                                if (!availableRaces.isEmpty()) {
                                    AbstractRace selectedRace = availableRaces.get(currentRaceIndex);
                                    FRNetwork.sendToServer(new RaceSelectionC2SPacket(selectedRace.getId()));
                                    this.onClose();
                                }
                            })
                    .bounds(singleStartX, bottomY, btnWidth, buttonHeight)
                    .sliceParams(9, 2).uv(196, 0)
                    .textColors(FRColors.WHITE, FRColors.INACTIVE_GRAY)
                    .build());
        }
        updatePanelButtons();
    }

    /**
     * Updates internal panel pagination buttons and their active/disabled textures
     */
    private void updatePanelButtons() {
        leftPanel.clearChildren();
        centerPanel.clearChildren();
        rightPanel.clearChildren();

        this.activeAbilityCards.clear();
        List<List<RaceAbility>> allPages = getAllAbilityPages();
        boolean hasAbilityPages = allPages.size() > 1;

        int gapBetweenButtonHeader = margin - 2;
        int headerHeight = btnSize;
        int headerRelX = margin + btnSize + gapBetweenButtonHeader;
        int headerWidth = this.panelWidth - (margin * 2) - (btnSize * 2) - (gapBetweenButtonHeader * 2);
        int subtitleGap = 4;
        int subtitleRelY = margin + headerHeight + subtitleGap;
        int cardWidth = this.panelWidth - (margin * 2);

        // PLATE "ABILITIES"
        Component abilitiesText = Component.translatable("gui.finesse_races.abilities");
        leftPanel.addChild(headerRelX, margin, new HeaderPlateWidget(
                leftPanel.getX() + headerRelX, leftPanel.getY() + margin,
                headerWidth, headerHeight, abilitiesText,
                TEXTURE_BACK, 17, 0, true, FRColors.WHITE
        ));

        int currentRelY;

        if (hasAbilityPages) {
            // MINI DOT PAGINATION
            MiniDotPaginationWidget miniPagination = new MiniDotPaginationWidget(
                    leftPanel.getX() + headerRelX, leftPanel.getY() + subtitleRelY,
                    headerWidth, allPages.size(), leftPageIndex,
                    TEXTURE_BUTT, true,
                    pageIndex -> {
                        this.leftPageIndex = pageIndex;
                        updatePanelButtons();
                    }
            );
            leftPanel.addChild(headerRelX, subtitleRelY, miniPagination);

            // Left panel - Previous page button "<<<"
            ImageButton leftPrevBtn = new ImageButton(
                    0, 0, btnSize, btnSize,
                    0, 0, btnSize,
                    TEXTURE_BUTT, 256, 256,
                    btn -> {
                        if (leftPageIndex > 0) {
                            leftPageIndex--;
                            updatePanelButtons();
                        }
                    }
            );
            leftPrevBtn.active = leftPageIndex > 0;
            leftPanel.addChild(margin, margin, leftPrevBtn);

            // Left panel - Next page button ">>>"
            ImageButton leftNextBtn = new ImageButton(
                    0, 0, btnSize, btnSize,
                    12, 0, btnSize,
                    TEXTURE_BUTT, 256, 256,
                    btn -> {
                        if (leftPageIndex < allPages.size() - 1) {
                            leftPageIndex++;
                            updatePanelButtons();
                        }
                    }
            );
            leftNextBtn.active = leftPageIndex < allPages.size() - 1;
            leftPanel.addChild(leftPanel.getWidth() - btnSize - margin, margin, leftNextBtn);

            // Shift cards down to leave space for pagination
            currentRelY = subtitleRelY + headerHeight + subtitleGap;
        } else {
            // Shift start Y coordinate up if there is only 1 page
            currentRelY = subtitleRelY;
        }

        // Adding cards to the left panel (Abilities)
        if (!allPages.isEmpty() && leftPageIndex < allPages.size()) {
            List<RaceAbility> currentAbilities = allPages.get(leftPageIndex);

            for (RaceAbility ability : currentAbilities) {
                int maxAllowedHeight = this.panelHeight - currentRelY - margin;

                AbilityCardWidget cardWidget = new AbilityCardWidget(
                        leftPanel.getX() + margin,
                        leftPanel.getY() + currentRelY,
                        cardWidth, maxAllowedHeight, ability, TEXTURE_BACK
                );
                leftPanel.addChild(margin, currentRelY, cardWidget);

                this.activeAbilityCards.add(cardWidget);
                currentRelY += cardWidget.getHeight() + 4;
            }
        }

        if (!availableRaces.isEmpty()) {
            AbstractRace currentRace = availableRaces.get(currentRaceIndex);

            // PLATE "NAME RACE"
            rightPanel.addChild(headerRelX, margin, new HeaderPlateWidget(
                    rightPanel.getX() + headerRelX, rightPanel.getY() + margin,
                    headerWidth, headerHeight, currentRace.getDisplayName(),
                    TEXTURE_BACK, currentRace.getPlateU(), currentRace.getPlateV(), true, FRColors.WHITE
            ));

            // TRAITS
            this.activeTraitPlates.clear();
            List<RaceTrait> traits = currentRace.getTraits();

            if (!traits.isEmpty()) {
                int traitHeight = 18;
                int traitMargin = 2;
                int currentTraitY = margin + headerHeight + margin;

                int iconSize = 12;
                int innerMargin = (traitHeight - iconSize) / 2;

                // MAX WIDTH TRAIT PLATE (Calculate)
                int maxTextWidth = 0;
                for (RaceTrait trait : traits) {
                    Component displayComponent = Component.literal(trait.getDisplayValue());
                    int textW = this.font.width(displayComponent);
                    if (textW > maxTextWidth) {
                        maxTextWidth = textW;
                    }
                }

                int calculatedPlateWidth = innerMargin + iconSize + innerMargin + maxTextWidth + innerMargin;
                int maxAllowedWidth = rightPanel.getWidth() - (margin * 2);
                int finalPlateWidth = Math.min(calculatedPlateWidth, maxAllowedWidth);

                // TODO: No center
                int centeredX = rightPanel.getX() + (rightPanel.getWidth() - finalPlateWidth) / 2;

                // CREATE TRAITS (MAX WIDTH)
                for (RaceTrait trait : traits) {
                    Component displayComponent = Component.literal(trait.getDisplayValue());

                    TraitPlateWidget traitWidget = new TraitPlateWidget(
                            centeredX,
                            rightPanel.getY() + currentTraitY,
                            finalPlateWidth, traitHeight,
                            displayComponent,
                            TEXTURE_BACK, TEXTURE_WIDG,
                            trait.getIconU(), trait.getIconV(),
                            FRColors.WHITE
                    );
                    traitWidget.setTooltip(Tooltip.create(trait.getTooltip()));

                    rightPanel.addChild(centeredX - rightPanel.getX(), currentTraitY, traitWidget);
                    this.activeTraitPlates.add(traitWidget);

                    currentTraitY += traitHeight + traitMargin;
                }
            }

            // PLATE "RACE STORY"
            Component storyText = Component.translatable("gui.finesse_races.race_story");
            centerPanel.addChild(headerRelX, margin, new HeaderPlateWidget(
                    centerPanel.getX() + headerRelX, centerPanel.getY() + margin,
                    headerWidth, headerHeight, storyText,
                    TEXTURE_BACK, 17, 17, true, FRColors.WHITE
            ));

            // Create story card to check needed pages
            int storyCardYWithPagination = subtitleRelY + headerHeight + subtitleGap;
            int maxStoryHeightWithPagination = this.panelHeight - storyCardYWithPagination - margin;

            StoryCardWidget storyWidget = new StoryCardWidget(
                    centerPanel.getX() + margin,
                    centerPanel.getY() + storyCardYWithPagination,
                    cardWidth, maxStoryHeightWithPagination,
                    currentRace,
                    TEXTURE_BACK,
                    pageIndex -> {
                        this.centerPageIndex = pageIndex;
                        updatePanelButtons();
                    }
            );
            storyWidget.setCurrentPage(centerPageIndex);

            int storyPages = storyWidget.getTotalPages();

            if (storyPages > 1) {
                // BUTTONS + PAGINATION FOR STORY
                MiniDotPaginationWidget centerPagination = new MiniDotPaginationWidget(
                        centerPanel.getX() + headerRelX, centerPanel.getY() + subtitleRelY,
                        headerWidth, storyPages, centerPageIndex,
                        TEXTURE_BUTT, true,
                        pageIndex -> {
                            this.centerPageIndex = pageIndex;
                            updatePanelButtons();
                        }
                );
                centerPanel.addChild(headerRelX, subtitleRelY, centerPagination);

                // BUTTON LEFT - story
                ImageButton centerPrevBtn = new ImageButton(
                        0, 0, btnSize, btnSize,
                        0, 0, btnSize, TEXTURE_BUTT, 256, 256,
                        btn -> {
                            if (centerPageIndex > 0) {
                                centerPageIndex--;
                                updatePanelButtons();
                            }
                        }
                );
                centerPrevBtn.active = centerPageIndex > 0;
                centerPanel.addChild(margin, margin, centerPrevBtn);

                // BUTTON RIGHT - story
                ImageButton centerNextBtn = new ImageButton(
                        0, 0, btnSize, btnSize,
                        12, 0, btnSize, TEXTURE_BUTT, 256, 256,
                        btn -> {
                            if (centerPageIndex < storyPages - 1) {
                                centerPageIndex++;
                                updatePanelButtons();
                            }
                        }
                );
                centerNextBtn.active = centerPageIndex < storyPages - 1;
                centerPanel.addChild(centerPanel.getWidth() - btnSize - margin, margin, centerNextBtn);

                // CARD "STORY"
                centerPanel.addChild(margin, storyCardYWithPagination, storyWidget);
            } else {
                // Shift story card up to replace pagination
                int shiftedY = subtitleRelY;
                storyWidget.setY(centerPanel.getY() + shiftedY);
                centerPanel.addChild(margin, shiftedY, storyWidget);
            }
        }
    }

    /**
     * Switches the selected race index and resets pagination
     */
    private void switchRace(int direction) {
        if (availableRaces.isEmpty()) return;
        currentRaceIndex += direction;

        if (currentRaceIndex < 0) {
            currentRaceIndex = availableRaces.size() - 1;
        } else if (currentRaceIndex >= availableRaces.size()) {
            currentRaceIndex = 0;
        }

        leftPageIndex = 0;
        centerPageIndex = 0;
        updatePanelButtons();

        // Update Pagination
        if (this.paginationWidget != null) {
            this.paginationWidget.setCurrentPage(currentRaceIndex);
        }
    }

    /**
     * Main render loop: draws panels, header plates, text, and ability cards
     */
    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);

        leftPanel.render(graphics, mouseX, mouseY, partialTick);
        centerPanel.render(graphics, mouseX, mouseY, partialTick);
        rightPanel.render(graphics, mouseX, mouseY, partialTick);

        super.render(graphics, mouseX, mouseY, partialTick);

        // Create tooltips in card ability
        for (AbilityCardWidget card : this.activeAbilityCards) {
            card.renderTooltips(graphics, mouseX, mouseY);
        }
    }

    /**
     * Splits ALL race abilities into paginated lists sorted by category priority (BUFF -> NEUTRAL -> DEBUFF)
     */
    private List<List<RaceAbility>> getAllAbilityPages() {
        List<List<RaceAbility>> pages = new ArrayList<>();
        if (availableRaces.isEmpty()) return pages;

        AbstractRace currentRace = availableRaces.get(currentRaceIndex);

        // Sort abilities: BUFF (0) -> NEUTRAL (1) -> DEBUFF (2)
        List<RaceAbility> allAbilities = currentRace.getAbilities().stream()
                .sorted(Comparator.comparingInt(a -> a.getCategory().getPriority()))
                .toList();

        if (allAbilities.isEmpty()) return pages;

        int cardWidth = this.panelWidth - (margin * 2);
        int innerPadding = 5;
        int textWidth = cardWidth - (innerPadding * 2);

        // Bottom margin
        int reservedTopSpace = margin + btnSize + 4 + btnSize + 6;
        int maxAvailableHeight = this.panelHeight - reservedTopSpace - margin;

        List<RaceAbility> currentPage = new ArrayList<>();
        int currentHeight = 0;

        for (RaceAbility ability : allAbilities) {
            boolean hasItems = !ability.getDisplayItems().isEmpty();
            int baseHeight = AbilityCardWidget.estimateBaseHeight(ability, cardWidth, hasItems);
            int totalLines = this.font.split(ability.getDescription(), textWidth).size();
            int requiredFullHeight = baseHeight + (totalLines * this.font.lineHeight);

            // If this page already has a card and the new card does not fit completely, move it to the next page
            if (!currentPage.isEmpty() && (currentHeight + requiredFullHeight) > maxAvailableHeight) {
                pages.add(currentPage);
                currentPage = new ArrayList<>();
                currentHeight = 0;
            }

            int heightToGive = Math.min(requiredFullHeight, maxAvailableHeight - currentHeight);

            currentPage.add(ability);
            currentHeight += heightToGive + 4;
        }
        pages.add(currentPage);

        return pages;
    }

    /**
     * Handles mouse click events for interactive panel widgets
     */
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (leftPanel.mouseClicked(mouseX, mouseY, button) ||
                centerPanel.mouseClicked(mouseX, mouseY, button) ||
                rightPanel.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /**
     * Determines whether the world should be frozen
     */
    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /**
     * A helper method to check whether the player is allowed to close the screen
     */
    private boolean canCloseScreen() {
        Player player = Minecraft.getInstance().player;
        if (player == null) return false;

        boolean hasRace = RaceManager.getRaceOfPlayer(player) != null;
        boolean hasOrb =
                player.getMainHandItem().getItem() instanceof RaceOrbItem ||
                player.getOffhandItem().getItem() instanceof RaceOrbItem;

        return hasRace && hasOrb;
    }

    /**
     * Allows the player to close the window using the ESCAPE key only if they opened it via an orb
     */
    @Override
    public boolean shouldCloseOnEsc() {
        return canCloseScreen();
    }

    /**
     * Handles mouse scrolling.
     */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {

        // 1. Scrolling inside cards (Priority 1)
        // Check ability cards (Left panel)
        for (AbilityCardWidget card : this.activeAbilityCards) {
            if (card.mouseScrolled(mouseX, mouseY, delta)) {
                return true;
            }
        }

        // Check story card (Center panel)
        for (GuiEventListener child : this.centerPanel.getChildren()) {
            if (child instanceof StoryCardWidget storyCard) {
                if (storyCard.mouseScrolled(mouseX, mouseY, delta)) {
                    return true;
                }
            }
        }

        // 2. Scrolling ability pages (Left panel)
        // If the card has only 1 page, we ignore it and allow the panel to scroll.
        if (mouseX >= leftPanel.getX() && mouseX <= leftPanel.getX() + leftPanel.getWidth() &&
                mouseY >= leftPanel.getY() && mouseY <= leftPanel.getY() + leftPanel.getHeight()) {

            // Check if the cursor is specifically over ANY ability card
            boolean isHoveringOverMultiPageCard = false;
            for (AbilityCardWidget card : this.activeAbilityCards) {
                if (
                        mouseX >= card.getX() &&
                        mouseX <= card.getX() + card.getWidth() &&
                        mouseY >= card.getY() &&
                        mouseY <= card.getY() + card.getHeight()
                ) {
                    if (card.getTotalPages() > 1) {
                        isHoveringOverMultiPageCard = true;
                    }
                    // We found the hovered card, no need to check the rest
                    break;
                }
            }

            // Scroll panel pages ONLY if we are NOT hovering over an ability card
            if (!isHoveringOverMultiPageCard) {
                List<List<RaceAbility>> allPages = getAllAbilityPages();

                // Scroll up (previous page)
                if (delta > 0 && leftPageIndex > 0) {
                    leftPageIndex--;
                    updatePanelButtons();
                    return true;
                }
                // Scroll down (next page)
                else if (delta < 0 && leftPageIndex < allPages.size() - 1) {
                    leftPageIndex++;
                    updatePanelButtons();
                    return true;
                }
            }
        }

        // 3. Standard screen scrolling
        if (super.mouseScrolled(mouseX, mouseY, delta)) {
            return true;
        }

        // Ignore if the mouse is completely outside the panels on the Y axis
        if (mouseY < leftPanel.getY() || mouseY > leftPanel.getY() + this.panelHeight) {
            return false;
        }

        int padding = 5;

        // 4. Race scrolling (Side global buttons)
        // Left race button (previous race)
        if (mouseX >= this.globalLeftBtnX - padding && mouseX <= this.globalLeftBtnX + this.globalNavBtnSize + padding) {
            int direction = (int) Math.signum(delta);
            switchRace(direction);
            return true;
        }

        // Right race button (next race)
        if (mouseX >= this.globalRightBtnX - padding && mouseX <= this.globalRightBtnX + this.globalNavBtnSize + padding) {
            int direction = -(int) Math.signum(delta);
            switchRace(direction);
            return true;
        }

        return false;
    }
}