using System;
using System.Reflection;
using Microsoft.Xna.Framework;
using Terraria;
using Terraria.ModLoader;
using Terraria.ModLoader.Default;

namespace MobileJoystick;

// Use tML's custom slot callbacks, shared loadout checks and packet handling.
internal static class MobileInventoryNative
{
	private const BindingFlags Private = BindingFlags.Instance | BindingFlags.NonPublic;
	private static readonly FieldInfo Accessories = typeof(ModAccessorySlotPlayer).GetField("exAccessorySlot", Private);
	private static readonly FieldInfo Dyes = typeof(ModAccessorySlotPlayer).GetField("exDyesAccessory", Private);
	private static readonly FieldInfo Hidden = typeof(ModAccessorySlotPlayer).GetField("exHideAccessory", Private);
	private static readonly FieldInfo DrawCounter = typeof(AccessorySlotLoader).GetField("slotDrawLoopCounter", Private);
	private static readonly Action<AccessorySlotLoader, Item[], int, int, bool, int, int, bool> DrawSlot = typeof(AccessorySlotLoader).GetMethod("DrawSlot", Private)
		?.CreateDelegate<Action<AccessorySlotLoader, Item[], int, int, bool, int, int, bool>>();

	internal static bool CanDrawModSlots => Accessories != null && Dyes != null && DrawCounter != null && DrawSlot != null;
	internal static bool[] ModVisibility => Hidden?.GetValue(Main.LocalPlayer.GetModPlayer<ModAccessorySlotPlayer>()) as bool[];
	internal static (Item[] Accessories, Item[] Dyes) GetModSlotItems(ModAccessorySlotPlayer player)
		=> ((Item[])Accessories.GetValue(player), (Item[])Dyes.GetValue(player));

	internal static void DrawModSlot(AccessorySlotLoader loader, Item[] items, int context, int index, Point position, bool enabled, bool skipInput)
	{
		object previousCounter = DrawCounter.GetValue(loader);
		DrawCounter.SetValue(loader, 0);
		try { DrawSlot(loader, items, context, index, !enabled, position.X, position.Y, skipInput); }
		finally { DrawCounter.SetValue(loader, previousCounter); }
	}
}
