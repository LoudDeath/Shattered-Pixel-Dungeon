// SPDX-License-Identifier: GPL-3.0-or-later
package com.shatteredpixel.shatteredpixeldungeon.desktop;

import com.shatteredpixel.shatteredpixeldungeon.Assets;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.TitleScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.Button;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndMessage;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndOptions;
import com.watabou.noosa.ColorBlock;
import com.watabou.noosa.Game;
import com.watabou.noosa.Image;
import com.watabou.noosa.audio.Sample;

// The artwork is local. The browser only opens after an explicit selection.
final class VkPlayCards extends TitleScene.Footer {
	private final Card[] cards = {
			new Card(0, "Cataclysm", "Cataclysm: Dark Days Ahead — Survivor Edition",
					"https://vkplay.ru/play/game/cataclysm-dark-days-ahead-survivor-edition-50785/", 0xffab77),
			new Card(1, "Mindustry Solo", "Mindustry Solo",
					"https://vkplay.ru/play/game/mindustry-solo-51922/", 0xffda73),
			new Card(2, Messages.get("vkplay.farm"), Messages.get("vkplay.farm"),
					"https://vkplay.ru/play/game/kartofun-52673/", 0xc6f28e)
	};
	private final RenderedTextBlock header = PixelScene.renderTextBlock(Messages.get("vkplay.more"), 7);
	private final ColorBlock leftRule = new ColorBlock(1, 1, 0xff947045);
	private final ColorBlock rightRule = new ColorBlock(1, 1, 0xff947045);

	VkPlayCards() {
		header.hardlight(0xffda85);
		add(header);
		add(leftRule);
		add(rightRule);
		for (Card card : cards) add(card);
	}

	@Override protected void layout() {
		// In a narrow portrait window use a thumbnail beside each title.
		boolean stack = width < 222;
		int gap = stack ? 1 : 4;
		boolean heading = height >= (stack ? 60 : 42);
		int cap = heading ? 12 : 0;
		int cardH = stack ? Math.min(25, ((int)height - cap - 2) / 3) : Math.min(44, (int)height - cap);
		int preferred = Math.max(76, Math.round((cardH - 14) * 3.2f) + 2);
		int cardW = stack ? (int)width - 8 : Math.min(preferred, ((int)width - 14) / 3);
		int rowW = stack ? cardW : cardW * 3 + gap * 2;
		float start = Math.round(centerX() - rowW / 2f);
		header.visible = leftRule.visible = rightRule.visible = heading;
		float top = Math.round(y + (height - cap - (stack ? 3 * cardH + 2 : cardH)) / 2f);
		if (heading) {
			header.setPos(centerX() - header.width()/2, top);
			PixelScene.align(header);
			leftRule.x = start;
			rightRule.x = Math.round(header.right()) + 5;
			leftRule.y = rightRule.y = top + 3;
			leftRule.size(Math.round(header.left()) - 5 - start, 1);
			rightRule.size(start + rowW - rightRule.x, 1);
		}
		for (int i = 0; i < cards.length; i++) {
			cards[i].inline = stack;
			cards[i].setRect(start + (stack ? 0 : i * (cardW + gap)),
					top + cap + (stack ? i * (cardH + gap) : 0), cardW, cardH);
		}
	}

	@Override public void fade(float alpha) {
		active = alpha == 1;
		header.alpha(alpha);
		leftRule.alpha(alpha);
		rightRule.alpha(alpha);
		for (Card card : cards) card.fade(alpha);
	}

	private static final class Card extends Button {
		private final int column, accent;
		private final String title, url;
		private final Image art = new Image("interfaces/vk_cards.png");
		private final ColorBlock edge = new ColorBlock(1, 1, 0xffffffff);
		private final ColorBlock panel = new ColorBlock(1, 1, 0xff171420);
		private final ColorBlock[] arrow = new ColorBlock[5];
		private final RenderedTextBlock label;
		private int frame = -1;
		private boolean inline, focused;

		Card(int column, String name, String title, String url, int accent) {
			this.column = column;
			this.title = title;
			this.url = url;
			this.accent = accent;
			add(edge);
			add(panel);
			add(art);
			label = PixelScene.renderTextBlock(name, 8);
			label.hardlight(0xfff3d9);
			add(label);
			for (int i = 0; i < arrow.length; i++) {
				arrow[i] = new ColorBlock(i == 0 ? 4 : 1, i == 1 ? 4 : 1, 0xff000000 | accent);
				add(arrow[i]);
			}
			edge.hardlight(0x93724d);
			animate();
		}

		@Override protected void layout() {
			super.layout();
			edge.x = x;
			edge.y = y;
			edge.size(width, height);
			panel.x = art.x = x + 1;
			panel.y = art.y = y + 1;
			panel.size(width - 2, height - 2);
			float artW = inline ? Math.min((height - 2) * 3.2f, width / 3) : width - 2;
			float artH = inline ? height - 2 : height - (height < 32 ? 12 : 14);
			art.scale.set(artW / 96, artH / 30);
			float baseline = inline ? centerY() : bottom() - (height < 32 ? 6 : 7);
			label.setPos(x + (inline ? artW + 5 : 5), baseline - label.height() / 2);
			PixelScene.align(label);
			for (int i = 0; i < arrow.length; i++) {
				arrow[i].x = right() - 5 - (i == 0 ? 3 : i - 1);
				arrow[i].y = Math.round(baseline) - 2 + Math.max(0, i - 1);
			}
		}

		private void animate() {
			int next = ((int)(Game.timeTotal * 10)) & 31;
			if (next != frame) {
				frame = next;
				art.frame(96 * column, 30 * frame, 96, 30);
			}
		}

		@Override public void update() {
			super.update();
			animate();
			if (focused != (hoverTip != null)) {
				focused = hoverTip != null;
				edge.hardlight(focused ? accent : 0x93724d);
				label.hardlight(focused ? accent : 0xfff3d9);
			}
		}

		void fade(float alpha) {
			edge.alpha(alpha);
			panel.alpha(alpha);
			art.alpha(alpha);
			label.alpha(alpha);
			for (ColorBlock block : arrow) block.alpha(alpha);
		}

		@Override protected String hoverText() {
			return title + " · VK Play";
		}

		@Override protected void onPointerDown() {
			art.brightness(1.25f);
			Sample.INSTANCE.play(Assets.Sounds.CLICK);
		}

		@Override protected void onPointerUp() {
			art.brightness(1f);
		}

		@Override protected void onClick() {
			Game.scene().addToFront(new WndOptions(title, Messages.get("vkplay.visit"),
					Messages.get("vkplay.open"), Messages.get("vkplay.cancel")) {
				@Override protected void onSelect(int index) {
					if (index == 0 && !Game.platform.openURI(url)) {
						Game.scene().addToFront(new WndMessage(Messages.get("vkplay.unavailable")));
					}
				}
			});
		}
	}
}
