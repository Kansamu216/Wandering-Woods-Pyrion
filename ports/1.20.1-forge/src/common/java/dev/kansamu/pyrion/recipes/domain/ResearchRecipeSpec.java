package dev.kansamu.pyrion.recipes.domain;

import java.util.List;
import java.util.Optional;

/** Loader-neutral research recipe model and the validation rules extracted from ResearchPlan. */
public record ResearchRecipeSpec(
        String id,
        String study,
        String finding,
        List<ResearchCellSpec> cells,
        List<ResearchBeatSpec> beats,
        Optional<ItemStackSpec> result) {
    public ResearchRecipeSpec {
        if (id == null || id.isBlank() || study == null || study.isBlank() || finding == null || finding.isBlank()) {
            throw new IllegalArgumentException("research recipe identity fields must be non-empty");
        }
        if (cells == null || cells.isEmpty() || cells.size() > 32) {
            throw new IllegalArgumentException("research recipe must have 1 to 32 cells");
        }
        if (beats == null || beats.isEmpty() || beats.size() > 64) {
            throw new IllegalArgumentException("research recipe must have 1 to 64 beats");
        }
        if (result == null) {
            result = Optional.empty();
        }
        cells = List.copyOf(cells);
        beats = List.copyOf(beats);
        validate(cells, beats, result);
    }

    private static void validate(List<ResearchCellSpec> cells, List<ResearchBeatSpec> beats, Optional<ItemStackSpec> result) {
        ResearchCellSpec first = cells.get(0);
        if (first.forward() != 0 || first.right() != 0 || beats.get(0).tick() != 0) {
            throw new IllegalArgumentException("research must start at (0,0) on tick zero");
        }
        for (int index = 0; index < cells.size(); index++) {
            ResearchCellSpec cell = cells.get(index);
            if ((cell.consume() || cell.pyrion() > 0)
                    && (index == 0 || result.isEmpty() || cell.consume() && cell.pyrion() > 0)) {
                throw new IllegalArgumentException("only a secondary sample in a transformation may be spent or drained");
            }
            if (index == 0) {
                continue;
            }
            boolean attached = false;
            for (ResearchCellSpec existing : cells.subList(0, index)) {
                int distance = Math.abs(cell.forward() - existing.forward())
                        + Math.abs(cell.right() - existing.right());
                if (distance == 0) {
                    throw new IllegalArgumentException("duplicate research cell at " + cell.forward() + "," + cell.right());
                }
                if (distance == 1) {
                    attached = true;
                }
            }
            if (!attached) {
                throw new IllegalArgumentException("each research cell must touch a previous cell");
            }
        }
        int lastTick = -1;
        int[] busyUntil = new int[cells.size()];
        for (ResearchBeatSpec beat : beats) {
            if (beat.cell() >= cells.size() || beat.tick() < lastTick || beat.tick() < busyUntil[beat.cell()]) {
                throw new IllegalArgumentException("invalid, out-of-order or overlapping research beat");
            }
            lastTick = beat.tick();
            busyUntil[beat.cell()] = beat.tick() + beat.duration();
        }
    }

    public boolean matches(RecipeInputSpec input) {
        if (input == null || input.size() != cells.size()) {
            return false;
        }
        for (int index = 0; index < cells.size(); index++) {
            if (!cells.get(index).accepts(input.getItem(index))) {
                return false;
            }
        }
        return true;
    }
}
