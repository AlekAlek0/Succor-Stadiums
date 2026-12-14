package net.alek.succorstadiums.screen.mobarenagui.ui;

import net.minecraft.client.gui.components.EditBox;
import net.minecraft.resources.Identifier;
import net.minecraft.core.Registry;

import java.util.stream.Collectors;
import java.util.Collection;
import java.util.ArrayList;
import java.util.List;

// SuggestionManager class
public class SuggestionManager {
    private final EditBox editBox;
    private final List<String> allSuggestions;
    private List<String> filteredSuggestions = new ArrayList<>();
    private int selectedSuggestion = 0;
    private int suggestionScrollOffset = 0;
    private final int maxVisibleSuggestions;

    public SuggestionManager(EditBox editBox, Registry<?> registry, int maxVisibleSuggestions) {
        this(editBox,
                registry.keySet().stream().map(Identifier::toString).sorted().collect(Collectors.toList()),
                maxVisibleSuggestions);
    }

    // For suggestion sources that aren't a registry like advancement IDs sent from the server
    public SuggestionManager(EditBox editBox, Collection<String> suggestions, int maxVisibleSuggestions) {
        this.editBox = editBox;
        this.allSuggestions = suggestions.stream().sorted().collect(Collectors.toList());
        this.maxVisibleSuggestions = maxVisibleSuggestions;
    }

    public void filterSuggestions(String textToFilter) {
        selectedSuggestion = 0;
        suggestionScrollOffset = 0;

        if (textToFilter.isEmpty()) {
            filteredSuggestions = new ArrayList<>();
            editBox.setSuggestion(null);
        } else {
            String finalTextToFilter = textToFilter.toLowerCase();
            filteredSuggestions = allSuggestions.stream()
                    .filter(s -> s.contains(finalTextToFilter))
                    .collect(Collectors.toList());

            if (!filteredSuggestions.isEmpty()) {
                String first = filteredSuggestions.getFirst();
                editBox.setSuggestion(first.startsWith(textToFilter) ? first.substring(textToFilter.length()) : null);
            } else {
                editBox.setSuggestion(null);
            }
        }
    }

    public boolean hasSuggestions() {
        return !filteredSuggestions.isEmpty();
    }

    public void applySuggestion() {
        if (selectedSuggestion >= 0 && selectedSuggestion < filteredSuggestions.size()) {
            editBox.setValue(filteredSuggestions.get(selectedSuggestion));
            editBox.setSuggestion(null);
            filteredSuggestions = new ArrayList<>();
            selectedSuggestion = 0;
            suggestionScrollOffset = 0;
        }
    }

    public void updateSuggestionSuffix() {
        if (!filteredSuggestions.isEmpty()) {
            String selected = filteredSuggestions.get(selectedSuggestion);
            String textToCompare = editBox.getValue();
            editBox.setSuggestion(selected.startsWith(textToCompare) ? selected.substring(textToCompare.length()) : null);
        }
    }

    public void scrollSuggestions(double vertical) {
        suggestionScrollOffset = (int) Math.clamp(suggestionScrollOffset - vertical, 0,
                Math.max(0, filteredSuggestions.size() - maxVisibleSuggestions)); // max(0, ...): clamp throws if max < min (short lists)
    }

    public void selectNextSuggestion() {
        selectedSuggestion = (selectedSuggestion + 1) % filteredSuggestions.size();
        if (selectedSuggestion >= suggestionScrollOffset + maxVisibleSuggestions) {
            suggestionScrollOffset = selectedSuggestion - maxVisibleSuggestions + 1;
        }
        updateSuggestionSuffix();
    }

    public void selectPreviousSuggestion() {
        selectedSuggestion = (selectedSuggestion - 1 + filteredSuggestions.size()) % filteredSuggestions.size();
        if (selectedSuggestion < suggestionScrollOffset) {
            suggestionScrollOffset = selectedSuggestion;
        }
        updateSuggestionSuffix();
    }

    public EditBox getEditBox() {
        return editBox;
    }

    public int getVisibleSuggestionsCount() {
        return Math.min(maxVisibleSuggestions, filteredSuggestions.size());
    }

    public String getSuggestion(int index) {
        return filteredSuggestions.get(index + suggestionScrollOffset);
    }

    public int getSelectedSuggestionIndex() {
        return selectedSuggestion;
    }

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