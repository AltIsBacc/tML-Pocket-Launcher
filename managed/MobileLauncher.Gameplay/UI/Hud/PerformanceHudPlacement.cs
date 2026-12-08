using System;
using System.Collections.Generic;
using Microsoft.Xna.Framework;
using Terraria;

namespace MobileJoystick;

internal static class PerformanceHudPlacement
{
	private static readonly List<Rectangle> obstacles = new();
	internal static void Clear() => obstacles.Clear();

	internal static void Gather(MobileInventoryLayout layout)
	{
		var safe = layout.SafeViewport;
		int width = layout.Width, height = layout.Height;
		obstacles.Clear();
		void Reserve(Rectangle box) {
			if (box.Width <= 0 || box.Height <= 0) return;
			box.Inflate(2, 2);
			if (safe.Intersects(box)) obstacles.Add(box);
		}
		Reserve(MobileJoystickLayout.CreateHotbarLayout(MobileJoystickConfig.Instance, width, height).Bounds);
		Reserve(layout.PlacedBounds(MobileInterfaceRegion.Life));
		Reserve(layout.PlacedBounds(MobileInterfaceRegion.Mana));
		if (Main.LocalPlayer.buffType[0] > 0) Reserve(layout.PlacedBounds(MobileInterfaceRegion.Buffs));
		Reserve(MobileResourceLayoutSystem.VisibleInfoBounds);
		if (MobileChatSystem.TryGetClosedHistoryBounds(new Rectangle(0, 0, width, height), out var history)) Reserve(history);
		if (Main.mapEnabled && Main.mapStyle == 1) Reserve(MobileMinimapSystem.VisibleHudBounds(width, height));
		var controls = MobileJoystickInput.Layout;
		if (controls.Buttons != null) foreach (var button in controls.Buttons)
			if (button.Launcher?.Flag("isVisible", true) != false) Reserve(MobileControlAvoidance.Bounds(button));
		if (controls.Sticks != null) for (int i = 0; i < controls.Sticks.Count; i++) {
			var stick = controls.Sticks[i];
			Reserve(MobileControlAvoidance.Bounds(stick.Center, new Vector2(stick.Radius)));
		}
		var panels = MobileControlAvoidance.Panels;
		for (int i = 0; i < panels.Count; i++) Reserve(panels[i].Bounds);
	}

	internal static Rectangle Place(Rectangle preferred, Rectangle safe) => FindSpace(preferred, safe, obstacles);
	internal static void ReservePanel(Rectangle box) { if (!box.IsEmpty) obstacles.Add(box); }

	internal static Rectangle FindSpace(Rectangle preferred, Rectangle safe, List<Rectangle> occupied)
	{
		if (!safe.Contains(preferred)) return Rectangle.Empty;
		bool free = true;
		foreach (var box in occupied) if (preferred.Intersects(box)) { free = false; break; }
		if (free) return preferred;

		// At a given height, jump past each blocking rectangle. Only its bottom edge
		// can open a new horizontal gap on the rows below.
		int lastX = safe.Right - preferred.Width, lastY = safe.Bottom - preferred.Height;
		for (int y = safe.Top; y <= lastY;) {
			int nextY = int.MaxValue;
			var best = Rectangle.Empty;
			for (int x = safe.Left; x <= lastX;) {
				var candidate = new Rectangle(x, y, preferred.Width, preferred.Height);
				int after = x, end = lastX;
				foreach (var box in occupied) {
					if (box.Top >= candidate.Bottom || box.Bottom <= y) continue;
					nextY = Math.Min(nextY, box.Bottom);
					if (box.Intersects(candidate)) after = Math.Max(after, box.Right);
					else if (box.Left >= candidate.Right) end = Math.Min(end, box.Left - candidate.Width);
				}
				if (after > x) { x = after; continue; }
				candidate.X = Math.Clamp(preferred.X, x, end);
				if (best.IsEmpty || Math.Abs(candidate.X - preferred.X) < Math.Abs(best.X - preferred.X)) best = candidate;
				x = end + 1;
			}
			if (!best.IsEmpty) return best;
			if (nextY > lastY) break;
			y = nextY;
		}
		return Rectangle.Empty;
	}
}
