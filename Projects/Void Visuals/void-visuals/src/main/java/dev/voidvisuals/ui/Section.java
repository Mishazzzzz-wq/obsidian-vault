package dev.voidvisuals.ui;

import dev.voidvisuals.module.Category;
import dev.voidvisuals.ui.page.ConfigsPage;
import dev.voidvisuals.ui.page.HomePage;
import dev.voidvisuals.ui.page.ModuleListPage;
import dev.voidvisuals.ui.page.Page;
import dev.voidvisuals.ui.page.PlaceholderPage;
import dev.voidvisuals.ui.page.SettingsPage;
import dev.voidvisuals.ui.widget.Icons;

import java.util.function.Function;

/** Top-level sidebar entries. Each one opens a root page; sub-pages remember which entry they belong to. */
public enum Section {
    HOME("Home", Icons::home, HomePage::new),
    VISUALS("Visuals", Icons::eye, s -> new ModuleListPage(s, Category.VISUALS)),
    COSMETICS("Cosmetics", Icons::shirt, dev.voidvisuals.ui.page.CosmeticsPage::new),
    CHARACTERS("Characters", Icons::figure, dev.voidvisuals.ui.page.CharactersPage::new),
    PACKS("Packs", Icons::layers, dev.voidvisuals.ui.page.PacksPage::new),
    NAMESWITCH("Nameswitch", Icons::user, dev.voidvisuals.ui.page.NameswitchPage::new),
    PVP("PvP", Icons::sword, s -> new ModuleListPage(s, Category.PVP)),
    UTILITY("Utility", Icons::crosshair, s -> new ModuleListPage(s, Category.UTILITY)),
    CONFIGS("Configs", Icons::sliders, ConfigsPage::new),
    SETTINGS("Settings", Icons::gear, SettingsPage::new);

    private final String label;
    private final Icons.Painter icon;
    private final Function<VVScreen, Page> factory;

    Section(String label, Icons.Painter icon, Function<VVScreen, Page> factory) {
        this.label = label;
        this.icon = icon;
        this.factory = factory;
    }

    public String label() {
        return label;
    }

    public Icons.Painter icon() {
        return icon;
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
