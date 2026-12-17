package dev.voidvisuals.ui;

import dev.voidvisuals.module.Category;
import dev.voidvisuals.ui.page.ConfigsPage;
import dev.voidvisuals.ui.page.HomePage;
import dev.voidvisuals.ui.page.ModuleListPage;
import dev.voidvisuals.ui.page.Page;
import dev.voidvisuals.ui.page.SettingsPage;

import java.util.function.Function;

/** Top-level sidebar entries. Each one opens a root page; sub-pages remember which entry they belong to. */
public enum Section {
    HOME("Home", HomePage::new),
    VISUALS("Visuals", s -> new ModuleListPage(s, Category.VISUALS)),
    COSMETICS("Cosmetics", dev.voidvisuals.ui.page.CosmeticsPage::new),
    CHARACTERS("Characters", dev.voidvisuals.ui.page.CharactersPage::new),
    NAMESWITCH("Nameswitch", dev.voidvisuals.ui.page.NameswitchPage::new),
    PVP("PvP", s -> new ModuleListPage(s, Category.PVP)),
    UTILITY("Utility", s -> new ModuleListPage(s, Category.UTILITY)),
    CONFIGS("Configs", ConfigsPage::new),
    SETTINGS("Settings", SettingsPage::new);

    private final String label;
    private final Function<VVScreen, Page> factory;

    Section(String label, Function<VVScreen, Page> factory) {
        this.label = label;
        this.factory = factory;
    }

    public String label() {
        return label;
    }

    public Page create(VVScreen screen) {
        return factory.apply(screen);
    }

    public static Section byName(String name) {
        for (Section s : values()) {
            if (s.name().equalsIgnoreCase(name)) {
                return s;
            }
        }
        return HOME;
    }
}
