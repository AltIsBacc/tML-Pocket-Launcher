using System;
using System.Collections.Generic;
using System.Reflection;
using Microsoft.Xna.Framework;
using Microsoft.Xna.Framework.Graphics;
using Microsoft.Xna.Framework.Input;
using Microsoft.Xna.Framework.Input.Touch;
using ReLogic.Graphics;
using Terraria;
using Terraria.GameContent;
using Terraria.GameInput;

namespace MobileJoystick;

// Coordinates are relative to the currently drawn panels. A finger retains its original
// key or mouse region until release, including when another finger opens a game menu.
internal static class InputDeviceHud
{
	internal static bool KeyboardOpen { get; set; }
	internal static bool MouseOpen { get; set; }
	internal static Rectangle KeyboardBounds { get; private set; }
	internal static Rectangle MouseBounds { get; private set; }
	private static Rectangle keyboardShortcut, mouseShortcut, drawnKeyboard, drawnMouse;
	internal static bool MouseVisible => MouseOpen && !MouseBounds.IsEmpty && Available;
	internal static bool HasTargets => !keyboardShortcut.IsEmpty || !mouseShortcut.IsEmpty || KeyboardOpen || MouseOpen;
	internal static bool Available => Main.hasFocus && !Main.dedServ && MobileJoystickConfig.Instance?.EnableMobileControls == true;
	private static bool WorldLayout => !Main.gameMenu && !Main.hideUI && !Main.playerInventory &&
		!Main.ingameOptionsWindow && !Main.inFancyUI && !Main.mapFullscreen && !Main.drawingPlayerChat &&
		!Main.editChest && !Main.editSign && !MobileChatSystem.IsOpen && Main.LocalPlayer is { active: true, dead: false, talkNPC: < 0 } &&
		!Main.hairWindow;

	private readonly record struct Cap(Keys Key, string Label, float Units = 1f);
	private static Cap K(Keys key, string label = null, float size = 1) => new(key, label ?? key.ToString(), size);
	private static readonly Cap[][] Rows = {
		new[] { K(Keys.Escape,"Esc"), K(Keys.F1), K(Keys.F2), K(Keys.F3), K(Keys.F4), K(Keys.F5), K(Keys.F6), K(Keys.F7),
			K(Keys.F8), K(Keys.F9), K(Keys.F10), K(Keys.F11), K(Keys.F12), K(Keys.Delete,"Del") },
		new[] { K(Keys.OemTilde,"~"), K(Keys.D1,"1"), K(Keys.D2,"2"), K(Keys.D3,"3"), K(Keys.D4,"4"), K(Keys.D5,"5"),
			K(Keys.D6,"6"), K(Keys.D7,"7"), K(Keys.D8,"8"), K(Keys.D9,"9"), K(Keys.D0,"0"), K(Keys.OemMinus,"-"), K(Keys.OemPlus,"="), K(Keys.Back,"Back",2) },
		new[] { K(Keys.Tab,"Tab",1.5f), K(Keys.Q), K(Keys.W), K(Keys.E), K(Keys.R), K(Keys.T), K(Keys.Y), K(Keys.U),
			K(Keys.I), K(Keys.O), K(Keys.P), K(Keys.OemOpenBrackets,"["), K(Keys.OemCloseBrackets,"]"), K(Keys.OemPipe,"\\",1.5f) },
		new[] { K(Keys.CapsLock,"Caps",1.8f), K(Keys.A), K(Keys.S), K(Keys.D), K(Keys.F), K(Keys.G), K(Keys.H), K(Keys.J),
			K(Keys.K), K(Keys.L), K(Keys.OemSemicolon,";"), K(Keys.OemQuotes,"'"), K(Keys.Enter,"Enter",2.2f) },
		new[] { K(Keys.LeftShift,"Shift",2.2f), K(Keys.Z), K(Keys.X), K(Keys.C), K(Keys.V), K(Keys.B), K(Keys.N), K(Keys.M),
			K(Keys.OemComma,","), K(Keys.OemPeriod,"."), K(Keys.OemQuestion,"/"), K(Keys.RightShift,"Shift",1.8f), K(Keys.Up,"↑") },
		new[] { K(Keys.LeftControl,"Ctrl",1.5f), K(Keys.LeftAlt,"Alt",1.3f), K(Keys.Space,"Space",5.8f), K(Keys.RightAlt,"Alt",1.3f),
			K(Keys.RightControl,"Ctrl",1.5f), K(Keys.Left,"←"), K(Keys.Down,"↓"), K(Keys.Right,"→") },
	};
	private static readonly List<(Cap Cap, Rectangle Box)> caps = new();
	private static readonly Dictionary<string, Vector2> labelSizes = new(StringComparer.Ordinal);
	private static DynamicSpriteFont labelFont;
	private static Rectangle measuredKeyboard;
	private static readonly Color Accent = new(105, 205, 255), Ink = new(225, 237, 248), Deck = new Color(16, 24, 38) * .94f;
	private static readonly Color KeyFace = new(48, 63, 84), HomeFace = new(52, 83, 105);
	private enum Part { Frame, Key, Left, Right, Wheel, Pad, KeyboardTitle, MouseTitle }
	private struct Contact {
		public Part Part;
		public Keys Key;
		public Vector2 Last;
		public float WheelTravel;
		public bool Scrolled;
		public Point Grip;
		public Rectangle DragBox;
		public bool Dragged;
	}
	private static Rectangle viewport;
	private static readonly Dictionary<int, Contact> fingers = new();
	private static readonly List<int> stale = new();
	private static readonly HashSet<Keys> pressed = new();
	private static readonly List<Keys> newKeys = new();
	private static readonly Action<char> sendText = typeof(TextInputEXT)
		.GetMethod("OnTextInput", BindingFlags.Static | BindingFlags.NonPublic | BindingFlags.Public)
		.CreateDelegate<Action<char>>();
	private static bool capsLock;
	private static Vector2 motion;
	private static Vector2? pointer;
	private static int scroll;
	private static bool middleClick;
	private static int? wheelReading;
	private static int wheelDirection;
	private static long wheelFlashUntil;
	internal static bool CapturedThisSample { get; set; }
	internal static bool TouchLeftDown {
		get {
			foreach (var finger in fingers.Values) if (finger.Part == Part.Left) return true;
			return false;
		}
	}

	internal static void ResetContacts()
	{
		fingers.Clear(); pressed.Clear(); newKeys.Clear();
		scroll = 0; middleClick = false; motion = default; pointer = null;
		wheelReading = null; wheelFlashUntil = 0; CapturedThisSample = false;
		KeyboardBounds = MouseBounds = Rectangle.Empty;
		keyboardShortcut = mouseShortcut = Rectangle.Empty;
	}

	private static Rectangle Header(Rectangle panel) => new(panel.X, panel.Y, panel.Width, Math.Max(1, panel.Height / 7));
	private static Rectangle Close(Rectangle panel) {
		int span = Math.Min(panel.Width / 3, Math.Max(Header(panel).Height, panel.Height / 6));
		return new(panel.Right - span, panel.Top, span, span);
	}
	private static Rectangle Section(Rectangle r, float x, float y, float w, float h)
		=> new(r.X + (int)(x * r.Width), r.Y + (int)(y * r.Height), Math.Max(1,(int)(w * r.Width)), Math.Max(1,(int)(h * r.Height)));
	private static Rectangle Wheel(Rectangle r) => Section(r,.40f,.19f,.20f,.32f);
	private static Vector2 Pixel(Vector2 normalized) => normalized * new Vector2(PlayerInput.RealScreenWidth, PlayerInput.RealScreenHeight);
	internal static bool Hit(Vector2 normalized) {
		if (!Available || !MobileJoystickConfig.Instance.EnableTouchInput) return false;
		Point point = Pixel(normalized).ToPoint();
		return keyboardShortcut.Contains(point) || mouseShortcut.Contains(point) ||
			KeyboardOpen && KeyboardBounds.Contains(point) || MouseOpen && MouseBounds.Contains(point);
	}

	internal static bool Consume(int id, TouchLocationState state, Vector2 normalized)
	{
		bool owned = fingers.TryGetValue(id, out var contact);
		if (!owned && (state != TouchLocationState.Pressed || !Hit(normalized))) return false;
		CapturedThisSample = true;
		Vector2 p = Pixel(normalized);
		if (!owned) {
			contact.Last = p;
			var point = p.ToPoint();
			if (keyboardShortcut.Contains(point)) KeyboardOpen = !KeyboardOpen;
			else if (mouseShortcut.Contains(point)) MouseOpen = !MouseOpen;
			else if (KeyboardOpen && KeyboardBounds.Contains(point) && !(MouseOpen && MouseBounds.Contains(point))) {
				if (Close(KeyboardBounds).Contains(point)) KeyboardOpen = false;
				else if (Header(KeyboardBounds).Contains(point)) StartDrag(ref contact, Part.KeyboardTitle, KeyboardBounds, point);
				else foreach (var cap in caps) if (cap.Box.Contains(point)) {
					contact.Part = Part.Key; contact.Key = cap.Cap.Key;
					newKeys.Add(contact.Key);
					break;
				}
			} else {
				if (Close(MouseBounds).Contains(point)) MouseOpen = false;
				else if (Header(MouseBounds).Contains(point)) StartDrag(ref contact, Part.MouseTitle, MouseBounds, point);
				else contact.Part = MousePart(MouseBounds, point);
				if (contact.Part is Part.Pad or Part.Left or Part.Right or Part.Wheel)
					pointer ??= MobileMouseButtons.LastPointer;
			}
		}
		bool keyboardContact = contact.Part is Part.Key or Part.KeyboardTitle;
		if (!Available || (keyboardContact ? !KeyboardOpen : !MouseOpen))
			contact.Part = Part.Frame;
		if (contact.Part is Part.KeyboardTitle or Part.MouseTitle && !viewport.IsEmpty) {
			var box = contact.DragBox;
			box.X = Math.Clamp((int)p.X - contact.Grip.X, viewport.Left, Math.Max(viewport.Left, viewport.Right - box.Width));
			box.Y = Math.Clamp((int)p.Y - contact.Grip.Y, viewport.Top, Math.Max(viewport.Top, viewport.Bottom - box.Height));
			contact.Dragged |= box != contact.DragBox;
			contact.DragBox = box;
			if (contact.Dragged && state == TouchLocationState.Released) SavePlacement(contact);
		}
		Vector2 delta = p - contact.Last;
		if (contact.Part == Part.Pad) motion += delta;
		if (contact.Part == Part.Wheel) {
			float threshold = Math.Max(8f, MouseBounds.Height * .085f);
			contact.WheelTravel -= delta.Y;
			int steps = (int)(contact.WheelTravel / threshold);
			if (steps != 0) { scroll += steps; contact.Scrolled = true; contact.WheelTravel -= steps * threshold; }
			if (state == TouchLocationState.Released && !contact.Scrolled) middleClick = true;
		}
		contact.Last = p;
		if (state == TouchLocationState.Released) fingers.Remove(id);
		else fingers[id] = contact;
		return true;
	}

	private static void StartDrag(ref Contact contact, Part title, Rectangle box, Point point)
	{
		foreach (var other in fingers.Values) if (other.Part == title) return;
		contact.Part = title;
		contact.Grip = new Point(point.X - box.X, point.Y - box.Y);
		contact.DragBox = box;
	}

	private static void SavePlacement(Contact contact)
	{
		bool keyboard = contact.Part == Part.KeyboardTitle;
		var box = contact.DragBox;
		var placement = new MobileJoystickConfig.PanelPlacement(
			(float)(box.X - viewport.X) / Math.Max(1, viewport.Width - box.Width),
			(float)(box.Y - viewport.Y) / Math.Max(1, viewport.Height - box.Height),
			box.Width / (PanelUnit(viewport) * (keyboard ? 565 : 119)));
		var config = MobileJoystickConfig.Instance;
		if (keyboard) config.KeyboardPanelPlacement = placement;
		else config.MousePanelPlacement = placement;
		try { config.SaveFromMobileMenu(); }
		catch (Exception error) when (error is System.IO.IOException or UnauthorizedAccessException) {
			MobileControlsSession.Logger.Warn("Could not save input panel position", error);
		}
	}

	private static Part MousePart(Rectangle panel, Point p)
	{
		if (Wheel(panel).Contains(p)) return Part.Wheel;
		return p.Y >= panel.Y + panel.Height * .53f ? Part.Pad : p.X < panel.Center.X ? Part.Left : Part.Right;
	}

	internal static void FinishSample(HashSet<int> present)
	{
		pressed.Clear();
		if (fingers.Count == 0) { newKeys.Clear(); return; }
		stale.Clear();
		foreach (var (id, finger) in fingers) {
			if (!present.Contains(id)) stale.Add(id);
			else if (KeyboardOpen && finger.Part == Part.Key) pressed.Add(finger.Key);
		}
		foreach (int id in stale) fingers.Remove(id);
		if (newKeys.Count != 0) {
			var state = MergeKeys(Main.keyState);
			if (newKeys.Contains(Keys.CapsLock)) capsLock = !capsLock;
			bool shift = state.IsKeyDown(Keys.LeftShift) || state.IsKeyDown(Keys.RightShift);
			if (Available && KeyboardOpen && !state.IsKeyDown(Keys.LeftControl) && !state.IsKeyDown(Keys.RightControl)
				&& !state.IsKeyDown(Keys.LeftAlt) && !state.IsKeyDown(Keys.RightAlt)) {
				foreach (var key in newKeys) if (Character(key, shift, capsLock) is char ch) sendText(ch);
			}
			newKeys.Clear();
		}
	}

	private static char? Character(Keys key, bool shift, bool caps)
	{
		if (key is >= Keys.A and <= Keys.Z) return (char)((shift ^ caps ? 'A' : 'a') + (key - Keys.A));
		if (key is >= Keys.D0 and <= Keys.D9) return (shift ? ")!@#$%^&*(" : "0123456789")[key - Keys.D0];
		return key switch {
			Keys.Space => ' ', Keys.Back => '\b', Keys.Enter => '\r', Keys.Tab => '\t',
			Keys.OemTilde => shift ? '~' : (char)96, Keys.OemMinus => shift ? '_' : '-', Keys.OemPlus => shift ? '+' : '=',
			Keys.OemOpenBrackets => shift ? '{' : '[', Keys.OemCloseBrackets => shift ? '}' : ']',
			Keys.OemPipe => shift ? '|' : '\\', Keys.OemSemicolon => shift ? ':' : ';', Keys.OemQuotes => shift ? '"' : '\'',
			Keys.OemComma => shift ? '<' : ',', Keys.OemPeriod => shift ? '>' : '.', Keys.OemQuestion => shift ? '?' : '/',
			_ => null
		};
	}

	internal static KeyboardState MergeKeys(KeyboardState physical)
		=> pressed.Count != 0 && KeyboardOpen && Available ? MobileKeyboardBindings.Merge(physical, pressed) : physical;

	internal static bool ReadPanelPointer(ref Vector2 position, out bool down)
	{
		down = TouchLeftDown;
		if (!MouseVisible || !CapturedThisSample || pointer is not Vector2 target) return false;
		position = PointerTarget(target);
		return true;
	}

	private static Vector2 PointerTarget(Vector2 start) => Vector2.Clamp(start + motion * MobileJoystickConfig.Instance.CursorSensitivity,
		Vector2.Zero, new(Math.Max(0, PlayerInput.RealScreenWidth - 1), Math.Max(0, PlayerInput.RealScreenHeight - 1)));

	internal static MobileMouseButtons.Buttons ApplyMouse()
	{
		var buttons = MobileMouseButtons.Buttons.None;
		if (MouseVisible) {
			bool usingPanel = false;
			foreach (var finger in fingers.Values) {
				usingPanel |= finger.Part is Part.Left or Part.Right or Part.Wheel or Part.Pad;
				if (finger.Part == Part.Left) buttons |= MobileMouseButtons.Buttons.Left;
				if (finger.Part == Part.Right) buttons |= MobileMouseButtons.Buttons.Right;
			}
			if (middleClick) buttons |= MobileMouseButtons.Buttons.Middle;
			if (usingPanel || middleClick || scroll != 0 || motion != Vector2.Zero) {
				var target = PointerTarget(pointer ?? MobileMouseButtons.LastPointer);
				MobileMouseButtons.PositionPointer(target);
				MobileTrackpad.SetScreenPosition(target);
				pointer = target;
				MobileMouseButtons.Scroll(scroll);
			} else if (MobileTouchInput.UsingKeyboardMouse || MobileTouchInput.HasRawContacts && !CapturedThisSample) pointer = null;
			else if (pointer is Vector2 parked) MobileMouseButtons.PositionPointer(parked);
		} else pointer = null;
		middleClick = false; motion = default; scroll = 0;
		return buttons;
	}

	private static void LayoutKeys(Rectangle panel)
	{
		if (measuredKeyboard == panel) return;
		measuredKeyboard = panel;
		caps.Clear();
		var body = Section(panel,.015f,.16f,.97f,.81f);
		int gap = Math.Max(1,body.Height / 100);
		for (int r = 0; r < Rows.Length; r++) {
			var row = Rows[r];
			float total = 0;
			foreach (var key in row) total += key.Units;
			int x = body.X, y = body.Y + r * body.Height / Rows.Length;
			float offset = 0;
			foreach (var key in row) {
				offset += key.Units;
				int right = body.X + (int)MathF.Round(offset * body.Width / total);
				caps.Add((key, new(x + gap, y + gap, Math.Max(1,right - x - 2 * gap),
					Math.Max(1,body.Y + (r + 1) * body.Height / Rows.Length - y - 2 * gap))));
				x = right;
			}
		}
	}

	internal static void BeginDraw() => drawnKeyboard = drawnMouse = Rectangle.Empty;

	internal static void RecordButton(MobileControlButton button)
	{
		if (button.Action == MobileControlAction.KeyboardPanel || button.Launcher?.String("keycode") == "ACTION_KeyboardPanel")
			drawnKeyboard = MobileControlAvoidance.Bounds(button);
		if (button.Action == MobileControlAction.MousePanel || button.Launcher?.String("keycode") == "ACTION_MousePanel")
			drawnMouse = MobileControlAvoidance.Bounds(button);
	}

	internal static void Draw(SpriteBatch batch)
	{
		bool hadMouse = !MouseBounds.IsEmpty;
		KeyboardBounds = MouseBounds = keyboardShortcut = mouseShortcut = Rectangle.Empty;
		if (Available && FontAssets.MouseText?.IsLoaded == true) {
			var layout = new MobileInventoryLayout(PlayerInput.RealScreenWidth, PlayerInput.RealScreenHeight);
			var safe = layout.SafeViewport;
			viewport = safe;
			bool world = WorldLayout;
			if (world && (KeyboardOpen || MouseOpen)) PerformanceHudPlacement.Gather(layout);
			else PerformanceHudPlacement.Clear();
			int side = Math.Clamp((int)(Math.Min(safe.Width / 1280f, safe.Height / 610f) * 40), 1, Math.Max(1, safe.Height / 4));
			int x = Math.Max(0, safe.Right - side - Math.Max(2, side / 6));
			Rectangle Shortcut(Rectangle drawn, int y) => drawn.IsEmpty || MobileMenuSystem.DrawingEditorHud
				? new Rectangle(x, y, side, side) : world ? Rectangle.Empty : drawn;
			keyboardShortcut = Shortcut(drawnKeyboard, safe.Center.Y - side);
			mouseShortcut = Shortcut(drawnMouse, safe.Center.Y + 2);
			PerformanceHudPlacement.ReservePanel(keyboardShortcut);
			PerformanceHudPlacement.ReservePanel(mouseShortcut);
			batch.Begin(SpriteSortMode.Deferred, BlendState.AlphaBlend, SamplerState.LinearClamp,
				DepthStencilState.None, RasterizerState.CullCounterClockwise);
			try {
				if (KeyboardOpen) {
					KeyboardBounds = Fit(safe, true);
					if (!KeyboardBounds.IsEmpty) {
						PerformanceHudPlacement.ReservePanel(KeyboardBounds);
						LayoutKeys(KeyboardBounds);
						DrawKeyboard(batch);
					}
				}
				if (MouseOpen) {
					MouseBounds = Fit(safe, false);
					if (!MouseBounds.IsEmpty) DrawMouse(batch);
				}
				if (!keyboardShortcut.IsEmpty) DrawShortcut(batch, keyboardShortcut, MobileControlAction.KeyboardPanel, KeyboardOpen);
				if (!mouseShortcut.IsEmpty) DrawShortcut(batch, mouseShortcut, MobileControlAction.MousePanel, MouseOpen);
			} finally { batch.End(); }
		}
		if (hadMouse != !MouseBounds.IsEmpty) MobileTouchInput.SyncCursorSwitch();
	}

	private static void DrawShortcut(SpriteBatch batch, Rectangle box, MobileControlAction action, bool open)
	{
		NativeControlTheme.DrawKeycap(batch, box, open ? HomeFace : Deck);
		MobileControlArtwork.DrawActionIcon(batch, action, box.Center.ToVector2(), Math.Min(box.Width, box.Height) * .78f, open ? Accent : Ink);
	}

	private static float PanelUnit(Rectangle safe) => Math.Min(safe.Width / 1280f, safe.Height / 610f);

	private static Rectangle Fit(Rectangle safe, bool keyboard)
	{
		float unit = PanelUnit(safe);
		var title = keyboard ? Part.KeyboardTitle : Part.MouseTitle;
		foreach (var finger in fingers.Values)
			if (finger.Part == title) return finger.DragBox;
		var config = MobileJoystickConfig.Instance;
		var saved = keyboard ? config.KeyboardPanelPlacement : config.MousePanelPlacement;
		if (saved is { } pos && float.IsFinite(pos.X) && float.IsFinite(pos.Y) && float.IsFinite(pos.Scale)) {
			float scale = Math.Clamp(pos.Scale, .54f, 1f);
			int width = Math.Max(1, (int)MathF.Round(unit * (keyboard ? 565 : 119) * scale));
			int height = Math.Max(1, (int)MathF.Round(unit * (keyboard ? 242 : 171) * scale));
			return new Rectangle(safe.X + (int)MathF.Round(Math.Clamp(pos.X, 0f, 1f) * (safe.Width - width)),
				safe.Y + (int)MathF.Round(Math.Clamp(pos.Y, 0f, 1f) * (safe.Height - height)), width, height);
		}
		for (int percent = 100; percent >= 55; percent -= 15) {
			int w = Math.Max(1,(int)((keyboard ? 565 : 119) * unit * percent / 100));
			int h = Math.Max(1,(int)((keyboard ? 242 : 171) * unit * percent / 100));
			int x = keyboard ? safe.Center.X - w / 2 : safe.Right - w;
			var box = new Rectangle(x, safe.Bottom - h, w, h);
			var placed = PerformanceHudPlacement.Place(box, safe);
			if (!placed.IsEmpty) return placed;
		}
		return Rectangle.Empty;
	}

	private static void Label(SpriteBatch batch, Rectangle box, string text, Color color, float size = .72f)
	{
		var font = FontAssets.MouseText.Value;
		if (font != labelFont) { labelSizes.Clear(); labelFont = font; }
		if (!labelSizes.TryGetValue(text, out Vector2 measured)) labelSizes[text] = measured = font.MeasureString(text);
		float scale = Math.Min(box.Width * .91f / Math.Max(1, measured.X), box.Height * size / Math.Max(1, measured.Y));
		batch.DrawString(font, text, box.Center.ToVector2(), color, 0, measured * .5f, scale, SpriteEffects.None, 0);
	}

	private static void Title(SpriteBatch batch, Rectangle panel, string name)
	{
		var head = Header(panel);
		int indent = Math.Max(2, head.Height / 3);
		int gripWidth = Math.Max(2, head.Height / 2);
		int stroke = Math.Max(1, head.Height / 14);
		for (int i = -1; i <= 1; i++)
			batch.Draw(TextureAssets.MagicPixel.Value, new Rectangle(head.X + indent, head.Center.Y + i * stroke * 2, gripWidth, stroke), Ink * .6f);
		int captionX = head.X + 2 * indent + gripWidth;
		var caption = new Rectangle(captionX, head.Y, Math.Max(1, Math.Min(Close(panel).Left - captionX, 5 * head.Height)), head.Height);
		Label(batch, caption, MobileSettingsCatalog.Text(name), Ink);
		Label(batch, Close(panel), "×", Accent);
	}

	private static void DrawKeyboard(SpriteBatch batch)
	{
		NativeControlTheme.DrawKeycap(batch, KeyboardBounds, Deck);
		Title(batch, KeyboardBounds, "KeyboardPanel");
		var keyboard = Keyboard.GetState();
		foreach (var (cap, box) in caps) {
			bool down = keyboard.IsKeyDown(cap.Key);
			bool wasd = cap.Key is Keys.W or Keys.A or Keys.S or Keys.D;
			NativeControlTheme.DrawKeycap(batch, box, down ? Accent : wasd ? HomeFace : KeyFace);
			Label(batch, box, cap.Label, down ? Deck : Ink);
		}
	}

	private static void DrawMouse(SpriteBatch batch)
	{
		var box = MouseBounds;
		var state = Mouse.GetState();
		if (wheelReading.HasValue && wheelReading.Value != state.ScrollWheelValue) {
			wheelDirection = Math.Sign(unchecked(state.ScrollWheelValue - wheelReading.Value));
			wheelFlashUntil = Environment.TickCount64 + 220;
		}
		wheelReading = state.ScrollWheelValue;
		NativeControlTheme.DrawKeycap(batch, box, Deck, true);
		Title(batch, box, "MousePanel");
		var left = Section(box,.07f,.18f,.41f,.33f);
		var right = Section(box,.52f,.18f,.41f,.33f);
		NativeControlTheme.DrawKeycap(batch, left, state.LeftButton == ButtonState.Pressed ? Accent : KeyFace);
		NativeControlTheme.DrawKeycap(batch, right, state.RightButton == ButtonState.Pressed ? Accent : KeyFace);
		Label(batch, left, "L", Ink, .43f);
		Label(batch, right, "R", Ink, .43f);
		bool flash = Environment.TickCount64 < wheelFlashUntil;
		var wheel = Wheel(box);
		NativeControlTheme.DrawKeycap(batch, wheel, flash || state.MiddleButton == ButtonState.Pressed ? Accent : HomeFace, true);
		Label(batch, wheel, flash ? (wheelDirection > 0 ? "↑" : "↓") : "≡", Ink);
		for (int i = 0; i < 3; i++) batch.Draw(TextureAssets.MagicPixel.Value, Section(box,.37f,.68f + i * .04f,.26f,.009f), Ink * .42f);
	}
}
