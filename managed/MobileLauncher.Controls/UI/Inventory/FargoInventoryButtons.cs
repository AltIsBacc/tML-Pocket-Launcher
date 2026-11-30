using System.Collections.Generic;
using Terraria.UI;

namespace MobileJoystick;

public partial class MobileInventorySystem
{
    private static void RaiseFargoInventoryPanels(List<GameInterfaceLayer> layers)
    {
        if (!layers.Exists(layer => layer.Name == "Vanilla: Inventory")) return;
        var buttons = layers.FindAll(layer => layer.Name == "Fargos: Soul Toggler Toggler");
        var panels = layers.FindAll(layer => layer.Name is "Fargos: Difficulty Selection Menu" or "Fargos: Soul Toggler" or "Fargos: Active Skill Menu" or "ImproveGame: Player Stats");
        if (buttons.Count == 0 && panels.Count == 0) return;
        foreach (var layer in buttons) layers.Remove(layer);
        foreach (var layer in panels) layers.Remove(layer);
        int foreground = layers.FindIndex(layer => layer.Name == "Vanilla: Inventory") + 1;
        layers.InsertRange(foreground, buttons);
        layers.InsertRange(foreground + buttons.Count, panels);
    }
}
