package dev.bloom;

import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

import java.util.function.IntConsumer;
import java.util.function.IntFunction;

public class SettingSlider extends AbstractSliderButton {
	private final String label;
	private final int min;
	private final int max;
	private final IntConsumer setter;
	private final IntFunction<String> format;

	public SettingSlider(int x, int y, int w, int h, String label, int min, int max, int current,
	                     IntConsumer setter, IntFunction<String> format) {
		super(x, y, w, h, Component.empty(), (Math.max(min, Math.min(max, current)) - min) / (double) Math.max(1, max - min));
		this.label = label;
		this.min = min;
		this.max = max;
		this.setter = setter;
		this.format = format;
		this.updateMessage();
	}

	private int current() {
		return min + (int) Math.round(this.value * (max - min));
	}

	@Override
	protected void updateMessage() {
		this.setMessage(Component.literal(label + ": " + format.apply(current())));
	}

	@Override
	protected void applyValue() {
		setter.accept(current());
	}
}
