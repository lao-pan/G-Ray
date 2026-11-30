package gray;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Edits a draft; settings and current mesh are updated once when the screen closes. */
final class CatalogScreen extends GuiScreen {
    private enum Dialog { NONE, NEW, RENAME, DELETE, SHORTCUT, SEARCH_HELP, BULK_SHOW, BULK_HIDE }
    private static final int TOP = 106, ROW = 15;
    private final GRay.Client client;
    private final BlockCatalog catalog;
    private final List<Profile> profiles;
    private GuiTextField search, name;
    private GuiButton profileButton, defaultButton, previous, next, filterButton, showButton, hideButton, shortcutButton;
    private int selected, page, visibilityFilter, revision = -1;
    private Dialog dialog = Dialog.NONE;
    private String query = "", message = "", enable;
    private boolean changed;
    private List<BlockCatalog.Row> matches = Collections.emptyList(), results = Collections.emptyList();
    private List<String> showKeys = Collections.emptyList(), hideKeys = Collections.emptyList(), pendingKeys = Collections.emptyList();
    private int left, span;

    CatalogScreen(GRay.Client client, BlockCatalog catalog, List<Profile> profiles, String current) {
        this.client = client;
        this.catalog = catalog;
        this.profiles = new ArrayList<>(profiles);
        for (int i = 0; i < profiles.size(); ++i) {
            if (profiles.get(i).id.equals(current)) { selected = i; break; }
        }
    }

    private static String tr(String key) { return GRay.text(key); }
    private Profile profile() { return profiles.get(selected); }

    @Override public void func_73866_w_() {
        field_146292_n.clear();
        span = Math.max(240, Math.min(560, field_146294_l - 24));
        left = (field_146294_l - span) / 2;
        if (dialog != Dialog.NONE) { initDialog(); return; }
        search = new GuiTextField(field_146289_q, left + 1, 24, span - 24, 18);
        add(15, left + span - 19, 24, 19, "?");
        search.func_146203_f(96);
        search.func_146180_a(query);
        search.func_146195_b(true);
        add(0, left, 44, 18, "<");
        profileButton = add(1, left + 20, 44, span / 2 - 40, "");
        add(1, left + span / 2 - 18, 44, 18, ">");
        defaultButton = add(2, left + span / 2 + 2, 44, span - span / 2 - 2, "");
        int cell = span / 6;
        add(6, left, 64, cell - 2, tr("new")).field_146124_l = profiles.size() < Profile.MAX;
        add(7, left + cell, 64, cell - 2, tr("rename")).field_146124_l = !profile().builtIn();
        add(8, left + 2 * cell, 64, cell - 2, tr("delete")).field_146124_l = !profile().builtIn();
        shortcutButton = add(9, left + 3 * cell, 64, cell - 2, tr("shortcut"));
        shortcutButton.field_146124_l = !profile().builtIn();
        add(10, left + 4 * cell, 64, cell - 2, tr(profile().cave ? "style.cave" : "style.xray")).field_146124_l = !profile().builtIn();
        add(11, left + 5 * cell, 64, span - 5 * cell, tr("enable"));
        int bulkCell = span / 3;
        filterButton = add(12, left, 84, bulkCell - 2, "");
        showButton = add(13, left + bulkCell, 84, bulkCell - 2, tr("bulkShow"));
        hideButton = add(14, left + bulkCell * 2, 84, span - bulkCell * 2, tr("bulkHide"));
        int bottom = field_146295_m - 27;
        previous = add(3, left, bottom, 32, "<");
        next = add(4, left + 36, bottom, 32, ">");
        add(5, left + span - 72, bottom, 72, tr("done"));
        if (catalog.revision() != revision) refreshList();
        else filterView();
    }

    private void initDialog() {
        int center = field_146294_l / 2, mid = field_146295_m / 2;
        if (dialog == Dialog.SEARCH_HELP) {
            add(21, center - 42, mid + 45, 84, tr("done"));
            return;
        }
        if (dialog == Dialog.NEW || dialog == Dialog.RENAME) {
            String value = name == null ? dialog == Dialog.RENAME ? profile().name : "" : name.func_146179_b();
            name = new GuiTextField(field_146289_q, center - 99, mid - 10, 198, 19);
            name.func_146203_f(Profile.MAX_NAME);
            name.func_146180_a(value);
            name.func_146195_b(true);
        }
        if (dialog == Dialog.NEW) {
            add(20, center - 106, mid + 25, 68, tr("create"));
            add(23, center - 34, mid + 25, 68, tr("copy"));
            add(21, center + 38, mid + 25, 68, tr("cancel"));
            return;
        }
        if (dialog != Dialog.SHORTCUT) add(20, center - 100, mid + 25, 96, tr(dialog == Dialog.DELETE ? "delete" : "ok"));
        else add(22, center - 100, mid + 25, 96, tr("unbound"));
        add(21, center + 4, mid + 25, 96, tr("cancel"));
    }

    @SuppressWarnings("unchecked")
    private GuiButton add(int id, int x, int y, int width, String label) {
        GuiButton button = new GuiButton(id, x, y, width, 18, label);
        field_146292_n.add(button);
        return button;
    }

    private int perPage() { return Math.max(1, (field_146295_m - TOP - 44) / ROW); }
    private int pageCount() { return Math.max(1, (results.size() + perPage() - 1) / perPage()); }

    private void refreshList() {
        String language = field_146297_k.func_135016_M().func_135041_c().func_135034_a();
        matches = catalog.search(query, language);
        revision = catalog.revision();
        filterView();
    }

    private void filterView() {
        RuleSet rules = profile().rules;
        if (visibilityFilter == 0) results = matches;
        else {
            List<BlockCatalog.Row> filtered = new ArrayList<>();
            boolean visible = visibilityFilter == 1;
            for (BlockCatalog.Row row : matches) if (row.visible(rules) == visible) filtered.add(row);
            results = filtered;
        }
        showKeys = query.trim().isEmpty() ? Collections.emptyList() : catalog.bulkKeys(results, rules, true);
        hideKeys = query.trim().isEmpty() ? Collections.emptyList() : catalog.bulkKeys(results, rules, false);
        updateButtons();
    }

    private void updateButtons() {
        page = Math.min(page, pageCount() - 1);
        profileButton.field_146126_j = field_146289_q.func_78269_a(GRay.profileName(profile()), span / 2 - 50);
        defaultButton.field_146126_j = tr(profile().rules.defaultVisible ? "default.show" : "default.hide");
        previous.field_146124_l = page > 0;
        next.field_146124_l = page + 1 < pageCount();
        filterButton.field_146126_j = tr(visibilityFilter == 1 ? "viewShown" : visibilityFilter == 2 ? "viewHidden" : "viewAll");
        showButton.field_146124_l = !showKeys.isEmpty();
        hideButton.field_146124_l = !hideKeys.isEmpty();
    }

    @Override public void func_73876_c() {
        if (dialog != Dialog.NONE) {
            if (name != null) name.func_146178_a();
            return;
        }
        search.func_146178_a();
        if (revision != catalog.revision()) refreshList();
    }

    private void edit(Profile nextProfile) {
        profiles.set(selected, nextProfile);
        changed = true;
    }

    @Override protected void func_146284_a(GuiButton button) {
        switch (button.field_146127_k) {
            case 0: select(-1); break;
            case 1: select(1); break;
            case 2: edit(profile().withRules(profile().rules.invertDefault())); filterView(); break;
            case 3: paginate(-1); break;
            case 4: paginate(1); break;
            case 5: field_146297_k.func_147108_a(null); break;
            case 6: open(Dialog.NEW); break;
            case 7: open(Dialog.RENAME); break;
            case 8: open(Dialog.DELETE); break;
            case 9: open(Dialog.SHORTCUT); break;
            case 10: edit(profile().withCave(!profile().cave)); func_73866_w_(); break;
            case 11: enable = profile().id; field_146297_k.func_147108_a(null); break;
            case 12: visibilityFilter = (visibilityFilter + 1) % 3; page = 0; filterView(); break;
            case 13: bulk(true); break;
            case 14: bulk(false); break;
            case 15: open(Dialog.SEARCH_HELP); break;
            case 20: confirm(false); break;
            case 21: open(Dialog.NONE); break;
            case 22: edit(profile().withKey(0)); open(Dialog.NONE); break;
            case 23: confirm(true); break;
            default: break;
        }
    }

    private void select(int step) {
        selected = Math.floorMod(selected + step, profiles.size());
        func_73866_w_();
    }

    private void paginate(int step) {
        page = Math.min(pageCount() - 1, Math.max(0, page + step));
        updateButtons();
    }

    private void bulk(boolean visible) {
        catalog.loadOreTags(); // Include dictionary-only variants before fixing the exact target set.
        if (catalog.revision() != revision) refreshList();
        List<String> keys = visible ? showKeys : hideKeys;
        if (keys.isEmpty()) return;
        pendingKeys = keys;
        open(visible ? Dialog.BULK_SHOW : Dialog.BULK_HIDE);
    }

    private void open(Dialog nextDialog) {
        dialog = nextDialog;
        if (dialog != Dialog.BULK_SHOW && dialog != Dialog.BULK_HIDE) pendingKeys = Collections.emptyList();
        name = null;
        message = "";
        func_73866_w_();
    }

    private void confirm(boolean copyRules) {
        if (dialog == Dialog.BULK_SHOW || dialog == Dialog.BULK_HIDE) {
            if (!pendingKeys.isEmpty()) edit(profile().withRules(profile().rules.setAll(pendingKeys, dialog == Dialog.BULK_SHOW)));
        } else if (dialog == Dialog.DELETE && !profile().builtIn()) {
            profiles.remove(selected);
            selected = Math.min(selected, profiles.size() - 1);
            changed = true;
        } else if (dialog == Dialog.NEW || dialog == Dialog.RENAME) {
            String label = name.func_146179_b().trim();
            if (!Profile.validName(label)) { message = tr("invalidName"); return; }
            for (Profile item : profiles) {
                if (dialog == Dialog.RENAME && item == profile()) continue;
                if (Profile.nameKey(GRay.profileName(item)).equals(Profile.nameKey(label))) { message = tr("duplicateName"); return; }
            }
            if (dialog == Dialog.NEW) {
                if (profiles.size() >= Profile.MAX) return;
                profiles.add(Profile.create(label, profile(), copyRules));
                selected = profiles.size() - 1;
                changed = true;
            } else edit(profile().withName(label));
        }
        open(Dialog.NONE);
    }

    @Override protected void func_73869_a(char character, int key) {
        if (dialog != Dialog.NONE) {
            if (key == Keyboard.KEY_ESCAPE) { open(Dialog.NONE); return; }
            if (dialog == Dialog.SHORTCUT) {
                if (client.shortcutStatus(key) != ShortcutPolicy.Status.AVAILABLE || Keyboard.getKeyName(key) == null) { message = tr("reservedKey"); return; }
                for (Profile item : profiles) {
                    if (item != profile() && item.key == key) { message = tr("duplicateKey"); return; }
                }
                edit(profile().withKey(key));
                open(Dialog.NONE);
            } else if (key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) confirm(false);
            else if (name != null) name.func_146201_a(character, key);
            return;
        }
        if (key == Keyboard.KEY_PRIOR || key == Keyboard.KEY_NEXT) paginate(key == Keyboard.KEY_PRIOR ? -1 : 1);
        else if (key != Keyboard.KEY_ESCAPE && search.func_146201_a(character, key)) {
            String value = search.func_146179_b();
            if (!value.equals(query)) { query = value; page = 0; refreshList(); }
        } else super.func_73869_a(character, key);
    }

    @Override public void func_146274_d() {
        Dialog before = dialog;
        super.func_146274_d();
        if (before == Dialog.NONE && dialog == Dialog.NONE) {
            int wheel = Mouse.getEventDWheel();
            if (wheel != 0) paginate(wheel < 0 ? 1 : -1);
        }
    }

    @Override protected void func_73864_a(int x, int y, int button) {
        if (dialog != Dialog.NONE) {
            if (name != null) name.func_146192_a(x, y, button);
            super.func_73864_a(x, y, button);
            return;
        }
        search.func_146192_a(x, y, button);
        int row = (y - TOP) / ROW;
        int index = page * perPage() + row;
        if ((button == 0 || button == 1) && x >= left && x < left + span && y >= TOP && row < perPage() && index < results.size()) {
            BlockCatalog.Row entry = results.get(index);
            RuleSet rules = profile().rules;
            if (button == 1 && !rules.overrides().containsKey(entry.key)) return;
            edit(profile().withRules(rules.set(entry.key, button == 1 ? null : !entry.visible(rules))));
            filterView();
            return;
        }
        super.func_73864_a(x, y, button);
    }

    @Override public void func_73863_a(int mouseX, int mouseY, float delta) {
        func_146276_q_();
        func_73732_a(field_146289_q, tr("title"), field_146294_l / 2, 10, 0xf4f4f4);
        if (dialog != Dialog.NONE) { drawDialog(); super.func_73863_a(mouseX, mouseY, delta); return; }
        shortcutButton.field_146126_j = shortcutConflict() ? "! " + tr("shortcut") : tr("shortcut");
        search.func_146194_f();
        if (query.isEmpty() && !search.func_146206_l()) func_73731_b(field_146289_q, tr("search"), left + 6, 30, 0xaaaaaa);
        int count = perPage();
        RuleSet rules = profile().rules;
        for (int row = 0, index = page * count; row < count && index < results.size(); row++, index++) {
            BlockCatalog.Row entry = results.get(index);
            int y = TOP + row * ROW;
            boolean hover = mouseX >= left && mouseX < left + span && mouseY >= y && mouseY < y + ROW;
            func_73734_a(left, y, left + span, y + ROW - 1, hover ? 0xc24f5969 : 0x9d20242c);
            boolean shown = rules.visible(entry.id, entry.damage == null ? null : entry.key);
            func_73731_b(field_146289_q, shown ? "+" : "-", left + 4, y + 3, shown ? 0x82df9e : 0xff9696);
            String whole = entry.damage == null ? " [" + tr("wholeBlock") + "]" : "";
            String label = field_146289_q.func_78269_a(entry.label + whole + "  |  " + entry.key, span - 36);
            func_73731_b(field_146289_q, label, left + 16, y + 3, 0xf4f4f4);
            if (rules.overrides().containsKey(entry.key)) func_73731_b(field_146289_q, "*", left + span - 12, y + 3, 0xf7ce80);
        }
        if (results.isEmpty()) func_73731_b(field_146289_q, tr("empty"), left + 4, TOP + 5, 0xffffff);
        int bottom = field_146295_m - 27;
        String pages = (page + 1) + "/" + pageCount() + "  (" + results.size() + ")";
        func_73732_a(field_146289_q, pages, field_146294_l / 2, bottom + 5, 0xffffff);
        func_73732_a(field_146289_q, tr("help"), field_146294_l / 2, bottom - 12, 0xc0c0c0);
        super.func_73863_a(mouseX, mouseY, delta);
    }

    private boolean shortcutConflict() {
        return client.shortcutStatus(profile().key) == ShortcutPolicy.Status.CONFLICT;
    }

    private void drawDialog() {
        int mid = field_146295_m / 2, center = field_146294_l / 2;
        if (dialog == Dialog.SEARCH_HELP) {
            for (int i = 0; i < 6; ++i) {
                String line = field_146289_q.func_78269_a(tr("searchHelp." + i), span);
                func_73732_a(field_146289_q, line, center, mid - 42 + 13 * i, 0xffffff);
            }
            return;
        }
        if (dialog == Dialog.BULK_SHOW || dialog == Dialog.BULK_HIDE) {
            String heading = tr(dialog == Dialog.BULK_SHOW ? "bulkConfirmShow" : "bulkConfirmHide") + " " + pendingKeys.size();
            func_73732_a(field_146289_q, heading, center, mid - 23, 0xffffff);
            String text = field_146289_q.func_78269_a(tr("bulkScope") + ": " + GRay.profileName(profile()), span);
            func_73732_a(field_146289_q, text, center, mid - 6, 0xcacaca);
            func_73732_a(field_146289_q, field_146289_q.func_78269_a(query, span), center, mid + 8, 0xcacaca);
            return;
        }
        String label = dialog == Dialog.DELETE ? tr("deleteConfirm") + " " + profile().name
            : dialog == Dialog.SHORTCUT ? tr("pressKey") : tr(dialog == Dialog.NEW ? "newName" : "rename");
        func_73732_a(field_146289_q, field_146289_q.func_78269_a(label, span), center, mid - 32, 0xffffff);
        if (name != null) name.func_146194_f();
        if (dialog == Dialog.SHORTCUT) {
            String binding = profile().key == 0 ? tr("unbound") : Keyboard.getKeyName(profile().key);
            String current = tr("currentKey") + ": " + (binding == null ? profile().key : binding);
            func_73732_a(field_146289_q, current, center, mid - 10, 0xcacaca);
            if (shortcutConflict()) func_73732_a(field_146289_q, tr("shortcutConflict"), center, mid + 1, 0xff9a9a);
        }
        if (!message.isEmpty()) func_73732_a(field_146289_q, message, center, mid + 12, 0xff9a9a);
    }

    @Override public boolean func_73868_f() { return false; }

    @Override public void func_146281_b() {
        if (changed) { changed = false; client.saveProfiles(profiles, enable); }
        else if (enable != null) client.activate(enable);
        enable = null;
    }
}
