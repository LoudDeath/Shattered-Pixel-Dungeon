import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.shatteredpixel.shatteredpixeldungeon.desktop.DesktopPlatformSupport;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndOptions;
import com.watabou.noosa.Group;
import com.watabou.noosa.ui.Component;
import com.shatteredpixel.shatteredpixeldungeon.Badges;
import com.shatteredpixel.shatteredpixeldungeon.Statistics;
import com.badlogic.gdx.graphics.GL20;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.GamesInProgress;
import com.shatteredpixel.shatteredpixeldungeon.SPDSettings;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.desktop.VkPlayLauncher;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.HeroSelectScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.InterlevelScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.StartScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.TitleScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.WelcomeScene;
import com.watabou.noosa.Game;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

class VkSmoke {
    public static void main(String[] args) {
        require(args.length == 3 && Path.of(args[2]).toAbsolutePath().getParent().equals(
                Path.of(System.getProperty("user.home")).toAbsolutePath())
                && Path.of(System.getProperty("user.home")).getFileName().toString().startsWith("smoke-"),
                "Run with an isolated smoke-* home and a checkpoint in that directory");
        System.load(args[0]);
        System.setProperty("org.lwjgl.opengl.libname", args[0]);
        Path checkpoint = Path.of(args[2]);
        Thread test = new Thread(() -> {
            try {
                await("initial scene", () -> Game.scene() instanceof WelcomeScene || Game.scene() instanceof TitleScene);
                onRender(() -> {
                    require("4.0.3".equals(Game.version) && Game.versionCode == 932, "wrong release version");
                    require(Gdx.graphics.getWidth() > 0 && Gdx.graphics.getHeight() > 0, "display has no size");
                    System.out.println("PASS: release " + Game.version + ", renderer " + Gdx.gl.glGetString(GL20.GL_RENDERER));
                    if (!(Game.scene() instanceof TitleScene)) {
                        SPDSettings.intro(false);
                        Game.switchScene(TitleScene.class);
                    }
                    return null;
                });
                await("main menu", () -> Game.scene() instanceof TitleScene);
                System.out.println("PASS: game rendered the main menu");
                if (args[1].startsWith("menu")) {
                    verifyCards(checkpoint.getParent());
                    Gdx.app.exit();
                    return;
                }
                onRender(() -> {
                    click(button(Game.scene(), "btnNews"));
                    require(!Badges.platform.status().contains("NO TEXT"), "missing status text");
                    System.out.println(Badges.platform.status());
                    Game.switchScene(StartScene.class);
                    return null;
                });
                await("game slots", () -> Game.scene() instanceof StartScene);
                if (args[1].equals("create")) {
                    createAndSave(checkpoint);
                } else {
                    reload(checkpoint);
                }
                Gdx.app.exit();
            } catch (Throwable failure) {
                failure.printStackTrace();
                System.exit(2);
            }
        }, "windows-smoke-test");
        test.setDaemon(true);
        test.start();
        VkPlayLauncher.main(new String[]{args[1].equals("menu-en") ? "-my_ui_locale_arg=en-US" : "-my_ui_locale_arg=ru-RU"});
    }

    private static void shot(Path file) {
        Pixmap pixels = Pixmap.createFromFrameBuffer(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        PixmapIO.writePNG(Gdx.files.absolute(file.toString()), pixels, 6, true);
        pixels.dispose();
    }

    private static void verifyCards(Path dir) throws Exception {
        Thread.sleep(1400);
        Object[] cards = onRender(() -> {
            shot(dir.resolve("menu.png"));
            return (Object[])button(button(Game.scene(), "footer"), "cards");
        });
        int frame = onRender(() -> (int)button(cards[0], "frame"));
        Thread.sleep(480);
        onRender(() -> {
            shot(dir.resolve("animation.png"));
            require((int)button(cards[0], "frame") != frame, "animation did not advance");
            String[] targets = {
                "https://vkplay.ru/play/game/cataclysm-dark-days-ahead-survivor-edition-50785/",
                "https://vkplay.ru/play/game/mindustry-solo-51922/",
                "https://vkplay.ru/play/game/kartofun-52673/"
            };
            Field members = Group.class.getDeclaredField("members");
            members.setAccessible(true);
            java.util.List<String> opened = new java.util.ArrayList<>();
            var original = Game.platform;
            Game.platform = new DesktopPlatformSupport() {
                @Override public boolean openURI(String uri) { return opened.add(uri); }
            };
            try {
                for (int i=0; i<cards.length; i++) {
                    Component card = (Component)cards[i];
                    Component label = (Component)button(card, "label");
                    require(card.top() >= ((Component)button(Game.scene(),"btnAbout")).bottom(), "menu overlap");
                    require(card.bottom() <= ((Component)button(Game.scene(),"btnFade")).top(), "footer overlap");
                    require(label.right() <= card.right()-9 && label.bottom() <= card.bottom(), "label overflow");
                    click(card);
                    WndOptions popup = (WndOptions)((java.util.List<?>)members.get(Game.scene())).stream()
                            .filter(WndOptions.class::isInstance).findFirst().orElseThrow();
                    Method select = popup.getClass().getDeclaredMethod("onSelect", int.class);
                    select.setAccessible(true);
                    select.invoke(popup, 1);
                    require(opened.size()==i, "unexpected link on cancel");
                    select.invoke(popup, 0);
                    require(opened.get(i).equals(targets[i]), "wrong link");
                    popup.hide();
                }
            } finally { Game.platform = original; }
            System.out.println("PASS: animation, labels, cancel, three URLs, " + Game.width + "x" + Game.height);
            return null;
        });
    }

    private static void createAndSave(Path checkpoint) throws Exception {
        int slot = onRender(() -> {
            int empty = GamesInProgress.firstEmpty();
            require(empty > 0, "no free slot");
            GamesInProgress.curSlot = empty;
            GamesInProgress.selectedClass = HeroClass.WARRIOR;
            Game.switchScene(HeroSelectScene.class);
            return empty;
        });
        await("hero selection", () -> Game.scene() instanceof HeroSelectScene);
        onRender(() -> {
            click(button(Game.scene(), "startBtn"));
            return null;
        });
        enterGame();
        int moveTarget = onRender(() -> {
            require(Dungeon.depth == 1 && Dungeon.hero.heroClass == HeroClass.WARRIOR, "new run hero or depth mismatch");
            int origin = Dungeon.hero.pos;
            int width = Dungeon.level.width();
            for (int target : new int[]{origin - 1, origin + 1, origin - width, origin + width}) {
                int terrain = Dungeon.level.map[target];
                if ((terrain == Terrain.EMPTY || terrain == Terrain.EMPTY_DECO || terrain == Terrain.GRASS || terrain == Terrain.WATER)
                        && Dungeon.level.passable[target] && Actor.findChar(target) == null && Dungeon.level.heaps.get(target) == null) {
                    require(Dungeon.hero.handle(target), "move input was rejected");
                    Dungeon.hero.next();
                    return target;
                }
            }
            throw new IllegalStateException("no adjacent open tile");
        });
        await("hero moved to the selected tile", () -> Dungeon.hero.ready && Dungeon.hero.pos == moveTarget);
        Properties expected = onRender(() -> {
            Statistics.enemiesSlain = 9;
            Badges.validateMonstersSlain();
            require(!Badges.isUnlocked(Badges.Badge.MONSTERS_SLAIN_1), "premature badge");
            Statistics.enemiesSlain++;
            Badges.validateMonstersSlain();
            require(Badges.isUnlocked(Badges.Badge.MONSTERS_SLAIN_1), "missing badge");
            Statistics.enemiesSlain++;
            Badges.validateMonstersSlain();
            System.out.println("PASS: threshold 9, 10, 11");
            Dungeon.saveAll();
            require(GamesInProgress.gameExists(slot), "saved game is missing");
            Properties state = new Properties();
            state.setProperty("slot", Integer.toString(slot));
            state.setProperty("depth", Integer.toString(Dungeon.depth));
            state.setProperty("position", Integer.toString(Dungeon.hero.pos));
            state.setProperty("seed", Long.toString(Dungeon.seed));
            state.setProperty("health", Integer.toString(Dungeon.hero.HP));
            return state;
        });
        try (OutputStream output = Files.newOutputStream(checkpoint)) {
            expected.store(output, "Recorded in the first JVM");
        }
        System.out.println("PASS: generated floor 1, moved the warrior to tile " + moveTarget + " and saved slot " + slot);
    }

    private static void reload(Path checkpoint) throws Exception {
        Properties expected = new Properties();
        try (InputStream input = Files.newInputStream(checkpoint)) {
            expected.load(input);
        }
        int slot = Integer.parseInt(expected.getProperty("slot"));
        onRender(() -> {
            require(Badges.isUnlocked(Badges.Badge.MONSTERS_SLAIN_1), "badge lost");
            require(GamesInProgress.check(slot) != null, "saved slot was not listed after restarting");
            GamesInProgress.curSlot = slot;
            InterlevelScene.mode = InterlevelScene.Mode.CONTINUE;
            Game.switchScene(InterlevelScene.class);
            return null;
        });
        enterGame();
        onRender(() -> {
            require(Dungeon.hero.heroClass == HeroClass.WARRIOR, "hero class changed");
            require(Integer.parseInt(expected.getProperty("depth")) == Dungeon.depth, "depth changed");
            require(Integer.parseInt(expected.getProperty("position")) == Dungeon.hero.pos, "hero position changed");
            require(Long.parseLong(expected.getProperty("seed")) == Dungeon.seed, "seed changed");
            require(Integer.parseInt(expected.getProperty("health")) == Dungeon.hero.HP, "health changed");
            return null;
        });
        System.out.println("PASS: fresh process restored the floor, warrior, position, seed and health");
    }

    private static void enterGame() throws Exception {
        await("rendered dungeon and hero ready", () -> {
            if (Game.scene() instanceof InterlevelScene) {
                Object button = button(Game.scene(), "btnContinue");
                if (button != null && (boolean) button.getClass().getMethod("isActive").invoke(button)) {
                    click(button);
                }
            }
            return Game.scene() instanceof GameScene && Dungeon.hero != null && Dungeon.hero.ready;
        });
    }

    private static Object button(Object scene, String name) throws Exception {
        Field field = scene.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(scene);
    }

    private static void click(Object button) throws Exception {
        Method click = button.getClass().getDeclaredMethod("onClick");
        click.setAccessible(true);
        click.invoke(button);
    }

    private static void await(String description, Callable<Boolean> condition) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(45);
        while (System.nanoTime() < deadline) {
            if (Gdx.app != null && onRender(condition)) {
                return;
            }
            Thread.sleep(100);
        }
        throw new IllegalStateException("Timed out waiting for " + description);
    }

    private static <T> T onRender(Callable<T> action) throws Exception {
        CompletableFuture<T> result = new CompletableFuture<>();
        Gdx.app.postRunnable(() -> {
            try {
                result.complete(action.call());
            } catch (Throwable failure) {
                result.completeExceptionally(failure);
            }
        });
        return result.get(10, TimeUnit.SECONDS);
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }
}

