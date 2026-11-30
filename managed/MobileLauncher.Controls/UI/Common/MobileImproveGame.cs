using System;
using System.Reflection;
using Microsoft.Xna.Framework;
using Microsoft.Xna.Framework.Graphics;
using MonoMod.RuntimeDetour;
using Terraria;
using Terraria.GameInput;
using Terraria.UI;

namespace MobileJoystick;

public sealed partial class MobileExternalUiSystem
{
	private static Type fisherType, fisherSlotType;
	private static FieldInfo masterPinned, masterOpened;
	private static FieldInfo fisherPanel;
	private static Hook glowBatchHook;

	private static void LoadImproveGame(Assembly assembly)
	{
		fisherType = assembly.GetType("ImproveGame.UI.Autofisher.AutofisherGUI");
		fisherPanel = fisherType?.GetField("basePanel", Flags);
		fisherSlotType = assembly.GetType("ImproveGame.UIFramework.UIElements.ModItemSlot");
		var master = assembly.GetType("ImproveGame.UI.MasterControl.MasterControlGUI");
		masterPinned = master?.GetField("Pinned", BindingFlags.Public | BindingFlags.Static);
		masterOpened = master?.GetField("Opened", BindingFlags.Public | BindingFlags.Static);
		var rebegin = assembly.GetType("ImproveGame.Helpers.Extensions.SpriteBatchExtensions")?.GetMethod("ReBegin",
			Flags, null, new[] { typeof(SpriteBatch), typeof(Effect), typeof(Matrix) }, null);
		if (rebegin != null)
			glowBatchHook = new Hook(rebegin, (Action<Action<SpriteBatch, Effect, Matrix>, SpriteBatch, Effect, Matrix>)RestoreItemTransform);
	}

	private static void RestoreItemTransform(Action<SpriteBatch, Effect, Matrix> original, SpriteBatch batch, Effect effect, Matrix matrix)
	{
		// Both the glow pass and its cleanup must use the physical-pixel coordinates of the mobile bag.
		original(batch, effect, MobileInventorySystem.DrawingPhoneItems && batch == Main.spriteBatch ? Matrix.Identity : matrix);
	}

	internal static void PinTouchMasterControl()
	{
		if (masterPinned?.FieldType != typeof(bool) || masterOpened?.FieldType != typeof(bool) || (bool)masterPinned.GetValue(null)) return;
		// ImproveGame toggles Opened itself in ProcessTriggers, after our input pass.
		masterOpened.SetValue(null, false);
		masterPinned.SetValue(null, true);
	}

	internal static bool FisherOpen => fisherType != null && (drawingImprovePanels.Exists(IsFisher) || visibleImprovePanels.Exists(IsFisher));
	private static bool IsFisher((UIElement Root, float Scale, string Name) panel) => panel.Root.GetType() == fisherType;

	private static void PlaceFisherBelowBag(UIElement root)
	{
		if (root.GetType() != fisherType || fisherPanel?.GetValue(root) is not UIElement panel) return;
		float offset = 0;
		if (MobileInventorySystem.Active) {
			var layout = new MobileInventoryLayout(PlayerInput.RealScreenWidth, PlayerInput.RealScreenHeight);
			float gap = 4 * layout.Scale;
			float bagBottom = layout.PlacedBounds(MobileInterfaceRegion.InventoryItems).Bottom;
			float top = panel.Top.Pixels;
			float maxTop = (layout.SafeViewport.Bottom - gap) / Main.UIScale - panel.Height.Pixels;
			offset = Math.Max(0, Math.Min((bagBottom + gap) / Main.UIScale, maxTop) - top);
		}
		if (root.Top.Pixels == offset) return;
		root.Top.Pixels = offset;
		root.Recalculate();
	}

	internal static UIElement FisherSlotAt(Vector2 position)
	{
		if (fisherSlotType == null) return null;
		var panel = drawingImprovePanels.Find(IsFisher);
		if (panel.Root == null) panel = visibleImprovePanels.Find(IsFisher);
		if (panel.Root == null) return null;
		for (var element = panel.Root.GetElementAt(position / panel.Scale); element != null; element = element.Parent)
			if (element.GetType() == fisherSlotType) return element;
		return null;
	}

	private static void UnloadImproveGame()
	{
		glowBatchHook?.Dispose();
		glowBatchHook = null;
		masterPinned = masterOpened = null;
		fisherPanel = null;
		fisherType = fisherSlotType = null;
	}
}
