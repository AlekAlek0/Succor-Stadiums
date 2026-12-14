package net.alek.succorstadiums.screen.mobarenagui.ui;

import net.minecraft.client.gui.components.EditBox;
import net.minecraft.resources.Identifier;
import net.minecraft.core.Registry;

import java.util.stream.Collectors;
import java.util.Collection;
import java.util.ArrayList;
import java.util.List;

/**
 * The autocomplete for one ID text box: holds every possible ID (for example every entity type)
 * and works out which ones match what has been typed so far.
 * <p>
 * It only keeps the list and which row is selected; {@link SuggestionDropdown} draws it and
 * handles the keys and clicks. The gray "ghost text" after the cursor is the EditBox's own
 * suggestion feature, which this class fills in through {@code setSuggestion}.
 */
public class SuggestionManager {
    /** The text box this autocomplete belongs to. */
    private final EditBox editBox;
    /** Every possible ID, sorted A to Z. */
    private final List<String> allSuggestions;
    /** The IDs that contain what was typed (empty while the box is empty). */
    private List<String> filteredSuggestions = new ArrayList<>();
    /** Index into filteredSuggestions of the highlighted row. */
    private int selectedSuggestion = 0;
    /** How many matches are scrolled past at the top of the list. */
    private int suggestionScrollOffset = 0;
    /** Most rows shown at once; the rest are reached by scrolling. */
    private final int maxVisibleSuggestions;

    /**
     * Suggests every ID in a Minecraft registry. A registry is the game's list of everything of one
     * kind, such as all items or all entity types, each with an ID like "minecraft:zombie".
     */
    public SuggestionManager(EditBox editBox, Registry<?> registry, int maxVisibleSuggestions) {
        // keySet() is every ID in the registry; turn each into text like "minecraft:zombie" and sort A to Z
        this(editBox,
                registry.keySet().stream().map(Identifier::toString).sorted().collect(Collectors.toList()),
                maxVisibleSuggestions);
    }

    /** Suggests from any list of IDs that isn't a registry, like advancement IDs sent from the server. */
    public SuggestionManager(EditBox editBox, Collection<String> suggestions, int maxVisibleSuggestions) {
        this.editBox = editBox;
        this.allSuggestions = suggestions.stream().sorted().collect(Collectors.toList());
        this.maxVisibleSuggestions = maxVisibleSuggestions;
    }

    /**
     * Rebuilds the match list for the typed text (call whenever the text changes): every ID that
     * contains it anywhere, so "zomb" finds "minecraft:zombie". The first match becomes the ghost
     * text when it starts with what was typed.
     */
    public void filterSuggestions(String textToFilter) {
        // A new list: highlight its first row and scroll back to the top
        selectedSuggestion = 0;
        suggestionScrollOffset = 0;

        // An empty box shows no list and no ghost text
        if (textToFilter.isEmpty()) {
            filteredSuggestions = new ArrayList<>();
            editBox.setSuggestion(null);
        } else {
            // IDs are lowercase, so compare in lowercase ("Zomb" still finds zombie)
            String finalTextToFilter = textToFilter.toLowerCase();
            filteredSuggestions = allSuggestions.stream()
                    .filter(s -> s.contains(finalTextToFilter))
                    .collect(Collectors.toList());

            /* Ghost text is only the missing end of the ID: typing "minecraft:zom" shows "bie".
               If the match only contains the text in the middle, there's no end to show. */
            if (!filteredSuggestions.isEmpty()) {
                String first = filteredSuggestions.getFirst();
                editBox.setSuggestion(first.startsWith(textToFilter) ? first.substring(textToFilter.length()) : null);
            } else {
                editBox.setSuggestion(null);
            }
        }
    }

    /** True when something matches, so the list should be shown. */
    public boolean hasSuggestions() {
        return !filteredSuggestions.isEmpty();
    }

    /** Puts the highlighted ID in the text box and closes the list. */
    public void applySuggestion() {
        if (selectedSuggestion >= 0 && selectedSuggestion < filteredSuggestions.size()) {
            /* setValue also runs the box's responder, which calls filterSuggestions again; emptying
               the list afterwards is what closes it. */
            editBox.setValue(filteredSuggestions.get(selectedSuggestion));
            editBox.setSuggestion(null);
            filteredSuggestions = new ArrayList<>();
            selectedSuggestion = 0;
            suggestionScrollOffset = 0;
        }
    }

    /** Updates the ghost text to finish the highlighted ID (or hides it when that ID doesn't start with the text). */
    public void updateSuggestionSuffix() {
        if (!filteredSuggestions.isEmpty()) {
            String selected = filteredSuggestions.get(selectedSuggestion);
            String textToCompare = editBox.getValue();
            editBox.setSuggestion(selected.startsWith(textToCompare) ? selected.substring(textToCompare.length()) : null);
        }
    }

    /** Scrolls the list by the mouse wheel amount (positive = up), without going past either end. */
    public void scrollSuggestions(double vertical) {
        // The furthest it can scroll is where the last match is on the bottom row
        suggestionScrollOffset = (int) Math.clamp(suggestionScrollOffset - vertical, 0,
                Math.max(0, filteredSuggestions.size() - maxVisibleSuggestions)); // max(0, ...): clamp throws if max < min (short lists)
    }

    /** Highlights the next row (Down key), wrapping to the top, and scrolls to keep it visible. */
    public void selectNextSuggestion() {
        // % wraps past the last row back to 0
        selectedSuggestion = (selectedSuggestion + 1) % filteredSuggestions.size();
        scrollToSelected();
        updateSuggestionSuffix();
    }

    /** Highlights the previous row (Up key), wrapping to the bottom, and scrolls to keep it visible. */
    public void selectPreviousSuggestion() {
        // Adding size() first keeps it from going negative: from row 0 this wraps to the last row
        selectedSuggestion = (selectedSuggestion - 1 + filteredSuggestions.size()) % filteredSuggestions.size();
        scrollToSelected();
        updateSuggestionSuffix();
    }

    /**
     * Scrolls the list just enough to show the highlighted row. Both sides are checked because a
     * wrap jumps to the other end: Down on the last row goes to the top, Up on the first row goes
     * to the bottom. It also covers a list moved away with the mouse wheel before a key press.
     */
    private void scrollToSelected() {
        // Above the top visible row: scroll up so it becomes the top row
        if (selectedSuggestion < suggestionScrollOffset) {
            suggestionScrollOffset = selectedSuggestion;
        }
        // Below the last visible row: scroll down so it becomes the bottom row
        else if (selectedSuggestion >= suggestionScrollOffset + maxVisibleSuggestions) {
            suggestionScrollOffset = selectedSuggestion - maxVisibleSuggestions + 1;
        }
    }

    public EditBox getEditBox() {
        return editBox;
    }

    /** How many rows the list shows right now (fewer than the maximum when there are few matches). */
    public int getVisibleSuggestionsCount() {
        return Math.min(maxVisibleSuggestions, filteredSuggestions.size());
    }

    /** The ID on a visible row: index 0 is the top row on screen, not the first match. */
    public String getSuggestion(int index) {
        return filteredSuggestions.get(index + suggestionScrollOffset);
    }

    /** Index of the highlighted row among all matches (not only the visible ones). */
    public int getSelectedSuggestionIndex() {
        return selectedSuggestion;
    }

    /** Highlights a visible row (0 = the top row on screen), for example the one that was clicked. */
    public void setSelectedSuggestion(int visibleIndex) {
        this.selectedSuggestion = visibleIndex + suggestionScrollOffset;
        updateSuggestionSuffix();
    }

    public String getTypedText() {
        return editBox.getValue();
    }

    public int getSuggestionScrollOffset() {
        return suggestionScrollOffset;
    }

    public List<String> getFilteredSuggestions() {
        return filteredSuggestions;
    }
}