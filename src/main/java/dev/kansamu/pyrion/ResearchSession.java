package dev.kansamu.pyrion;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import static dev.kansamu.pyrion.ResearchTable.Top;

/** Busy state belongs to objects. Several players may work on a single connected surface. */
final class ResearchSession {
    private final RecipeHolder<ResearchPlan> recipe;
    private final Player researcher;
    private final List<ResearchPiece> pieces;
    private final Set<Top> links = new HashSet<>();
    private final long start;
    private int nextBeat;
    private int finish;

    private ResearchSession(RecipeHolder<ResearchPlan> recipe, Player researcher, List<ResearchPiece> pieces) {
        this.recipe = recipe;
        this.researcher = researcher;
        this.pieces = pieces;
        this.start = researcher.level().getGameTime();
    }

    static void start(ServerLevel level, ResearchPiece origin, Player player) {
        if (origin.session != null) return;
        var parents = surface(origin.top);
        var session = find(level, origin, player, parents, null);
        if (session == null && !instrument(origin.sample)) {
            // Tapping a specimen is safe only if one instrument can study it without consuming anything.
            for (var top : parents.keySet()) {
                for (var piece : top.pieces) {
                    if (piece.session != null || !instrument(piece.sample)) continue;
                    var candidate = find(level, piece, player, parents, origin);
                    if (candidate == null) continue;
                    if (session != null) return;
                    session = candidate;
                }
            }
        }
        if (session == null || !session.connect(parents)) return;
        for (var piece : session.pieces) piece.session = session;
        session.advance(level, session.pieces.getFirst());
    }

    static boolean instrument(ItemStack stack) {
        return stack.is(Pyrion.CRUCIBLE.get()) || Alchemy.Tool.of(stack) != null;
    }

    static String page(ServerLevel level, Top top, ResearchPiece target, Player player) {
        if (target != null && target.sample.is(Pyrion.RESEARCH_NOTE.get())) return FieldStudy.APPARITION.article();
        if (target != null && target.session != null) return target.session.page();
        var tool = target != null && instrument(target.sample) ? target : top.singleInstrument();
        if (tool != null) {
            var experiment = find(level, tool, player, surface(tool.top), target == tool ? null : target);
            if (experiment != null) return experiment.page();
            var extraction = Alchemy.Tool.of(tool.sample);
            if (extraction != null) return FieldJournal.topicPage(extraction.example().key());
        }
        if (target != null) {
            var sample = target.sample;
            if (sample.is(Pyrion.CRYSTAL.get()) || sample.getItem() instanceof SpellPage) return FieldStudy.APPARITION.article();
            if (sample.is(Pyrion.REED_SPRING.get())) return FieldStudy.RESONANCE.article();
            String key = WorkshopKnowledge.topic(new ItemStack(Pyrion.CRUCIBLE.get()), sample);
            if (key != null) return FieldJournal.topicPage(key);
        }
        return "desk";
    }

    private String page() {
        if (recipe.id().equals(Pyrion.id("research/guide_light"))) return "sample/guide";
        var key = WorkshopKnowledge.topic(pieces.getFirst().sample, pieces.getLast().sample);
        return key == null ? recipe.value().study().article() : FieldJournal.topicPage(key);
    }

    private static ResearchSession find(ServerLevel level, ResearchPiece origin, Player player,
                                        Map<Top, Top> parents, ResearchPiece tapped) {
        var candidates = level.getRecipeManager().getAllRecipesFor(ResearchPlan.TYPE.get()).stream()
                .filter(holder -> holder.value().cells().getFirst().accepts(origin.sample))
                .sorted(Comparator.<RecipeHolder<ResearchPlan>>comparingInt(holder -> holder.value().cells().size())
                        .reversed().thenComparing(RecipeHolder::id))
                .toList();
        if (candidates.isEmpty()) return null;
        var center = origin.position();
        var available = parents.keySet().stream().flatMap(top -> top.pieces.stream())
                .filter(piece -> piece != origin && piece.session == null)
                .sorted(Comparator.comparingDouble(piece -> center.distanceToSqr(piece.position())))
                .toList();
        ResearchSession best = null;
        double distance = Double.POSITIVE_INFINITY;
        for (var recipe : candidates) {
            var plan = recipe.value();
            if (tapped != null && plan.result().isPresent()) continue;
            if (recipe.id().equals(Pyrion.id("research/guide_light"))
                    && !WorkshopKnowledge.canStudyGuide(player)) continue;
            if (best != null && plan.cells().size() < best.pieces.size()) break;
            var group = match(origin, available, plan, tapped);
            if (group.isEmpty() || tapped != null && !group.contains(tapped)) continue;
            double cost = group.stream().mapToDouble(piece -> center.distanceToSqr(piece.position())).sum();
            if (cost < distance) {
                distance = cost;
                best = new ResearchSession(recipe, player, group);
            }
        }
        return best;
    }

    // Walk the actual tabletop once at activation. Diagonals and unloaded chunks never form links.
    private static Map<Top, Top> surface(Top origin) {
        var parents = new LinkedHashMap<Top, Top>();
        var queue = new ArrayDeque<Top>();
        parents.put(origin, origin);
        queue.add(origin);
        while (!queue.isEmpty()) {
            var current = queue.remove();
            for (var side : Direction.Plane.HORIZONTAL) {
                var next = current.neighbor(side.getStepX(), side.getStepZ());
                if (next == null || next.isRemoved() || parents.containsKey(next)) continue;
                parents.put(next, current);
                queue.add(next);
            }
        }
        return parents;
    }

    private boolean connect(Map<Top, Top> parents) {
        links.clear();
        for (var piece : pieces) {
            if (!parents.containsKey(piece.top)) return false;
            var cursor = piece.top;
            while (links.add(cursor)) cursor = parents.get(cursor);
        }
        return true;
    }

    private static List<ResearchPiece> match(ResearchPiece origin, List<ResearchPiece> available, ResearchPlan plan,
                                              ResearchPiece tapped) {
        var group = new ArrayList<ResearchPiece>();
        group.add(origin);
        for (int i = 1; i < plan.cells().size(); i++) {
            var cell = plan.cells().get(i);
            if (tapped != null && !group.contains(tapped) && cell.accepts(tapped.sample)) {
                group.add(tapped);
                continue;
            }
            var found = available.stream().filter(p -> !group.contains(p) && cell.accepts(p.sample)).findFirst();
            if (found.isEmpty()) return List.of();
            group.add(found.get());
        }
        return group;
    }

    void advance(ServerLevel level, ResearchPiece origin) {
        if (pieces.getFirst() != origin) return;
        if (researcher.isRemoved() || !researcher.isAlive() || researcher.level() != level
                || level.getRecipeManager().byKey(recipe.id()).orElse(null) != recipe
                || links.stream().anyMatch(Top::isRemoved) && !connect(surface(origin.top))) {
            cancel();
            return;
        }
        var plan = recipe.value();
        long elapsed = level.getGameTime() - start;
        while (nextBeat < plan.beats().size()) {
            var beat = plan.beats().get(nextBeat);
            if (elapsed < beat.tick()) break;
            var piece = pieces.get(beat.cell());
            if (beat.motion() == ResearchPlan.Motion.WAVE) {
                piece.from = origin.position().subtract(piece.position());
                piece.to = pieces.getLast().position().subtract(piece.position());
            } else if (beat.motion() == ResearchPlan.Motion.TRACE || beat.motion() == ResearchPlan.Motion.INFUSE) {
                piece.from = pieces.getLast().position().subtract(piece.position());
                piece.to = origin.position().subtract(piece.position());
                var specimen = pieces.getLast().sample;
                var essence = Alchemy.Essence.of(specimen);
                if (essence == null) essence = Alchemy.recipes().extract(specimen, Alchemy.Tool.of(origin.sample));
                piece.tint = essence == null ? plan.study().tint() : essence.tint;
            } else if (beat.motion() == ResearchPlan.Motion.TREE || beat.motion() == ResearchPlan.Motion.VEIN) {
                piece.from = pieces.getLast().position().subtract(piece.position());
            }
            piece.animate(beat.motion(), beat.duration(), start + beat.tick());
            beat.sound().ifPresent(sound -> level.playSound(null, piece.top.getBlockPos(), sound,
                    SoundSource.BLOCKS, beat.volume(), beat.pitch()));
            finish = Math.max(finish, beat.tick() + beat.duration());
            nextBeat++;
        }
        if (nextBeat == plan.beats().size() && elapsed >= finish) {
            if (!finish(plan, origin)) {
                cancel();
                return;
            }
            if (recipe.id().equals(Pyrion.id("research/guide_light"))) {
                WorkshopKnowledge.learn(researcher, "guide");
                return;
            } else if ((plan.study() == FieldStudy.ALCHEMY || plan.study().infusion != null) && plan.result().isEmpty()) {
                var specimen = pieces.getLast();
                if (WorkshopKnowledge.study(researcher, origin.sample, specimen.sample)
                        && WorkshopKnowledge.consumeSpecimen(specimen.sample) && specimen.top.pieces.contains(specimen)) {
                    specimen.top.remove(specimen);
                }
                if (recipe.id().equals(Pyrion.id("research/study_wood"))) return;
            }
            var signature = plan.study().infusion;
            if (signature != null && plan.result().isPresent() && plan.result().get().is(signature.plate.get())) {
                FieldJournal.record(researcher, FieldStudy.ALCHEMY, FieldStudy.OBSERVATION | FieldStudy.APPLICATION);
                FieldJournal.receive(researcher, plan.result().get());
                return;
            }
            FieldJournal.record(researcher, plan.study(), FieldStudy.OBSERVATION | plan.finding().bit);
            return;
        }
        level.scheduleTick(origin.top.getBlockPos(), Pyrion.RESEARCH_TABLE.get(), 1);
    }

    // Prepare every debit on copies. A cancelled experiment leaves the flask and all samples intact.
    private boolean finish(ResearchPlan plan, ResearchPiece origin) {
        var drained = new LinkedHashMap<ResearchPiece, ItemStack>();
        for (int i = 0; i < pieces.size(); i++) {
            var piece = pieces.get(i);
            var cell = plan.cells().get(i);
            if (piece.session != this || !piece.top.pieces.contains(piece) || !cell.accepts(piece.sample)) return false;
            if (cell.pyrion() == 0) continue;
            var flask = new FieldFlask.Reservoir(piece.sample.copy());
            var liquid = flask.drain(cell.pyrion(), IFluidHandler.FluidAction.EXECUTE);
            if (liquid.getAmount() != cell.pyrion()) return false;
            drained.put(piece, flask.getContainer());
        }
        release();
        drained.forEach((piece, flask) -> piece.top.transmute(piece, flask));
        for (int i = 1; i < pieces.size(); i++) {
            var piece = pieces.get(i);
            if (!plan.cells().get(i).consume()) continue;
            var remainder = piece.sample.getCraftingRemainingItem();
            if (remainder.isEmpty()) piece.top.remove(piece);
            else piece.top.transmute(piece, remainder);
        }
        plan.result().ifPresent(result -> origin.top.transmute(origin, result.copy()));
        return true;
    }

    void cancel() {
        release();
        for (var piece : pieces) piece.animate(ResearchPlan.Motion.REST, 0, 0);
    }

    private void release() {
        for (var piece : pieces) piece.session = null;
    }
}
