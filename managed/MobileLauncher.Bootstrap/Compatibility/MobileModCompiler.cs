using System.Reflection;
using Mono.Cecil;
using Mono.Cecil.Cil;
using MonoMod.Cil;
using MonoMod.RuntimeDetour;

namespace MobileLauncher.Bootstrap.Compatibility;

internal static class MobileModCompiler
{
    internal static ILHook UseReferencePack(MethodInfo compile, string directory)
    {
        var framework = Directory.GetFiles(directory, "*.dll");
        var names = framework.Select(Path.GetFileName).ToHashSet(StringComparer.OrdinalIgnoreCase);
        if (!names.Contains("System.Runtime.dll") || !names.Contains("netstandard.dll"))
            throw new InvalidDataException("Missing .NET 10 reference assemblies.");

        return new ILHook(compile, il =>
        {
            // tML converts the incoming paths to Roslyn references and then concatenates
            // its embedded desktop framework. Replace only that framework, preserving
            // the game's compiler, mod dependencies, symbols, diagnostics and PDB output.
            var cursor = new ILCursor(il);
            if (!compile.IsStatic || compile.GetParameters().ElementAtOrDefault(1)?.ParameterType != typeof(List<string>) ||
                !cursor.TryGotoNext(MoveType.Before,
                    op => op.OpCode == OpCodes.Call && op.Operand is MethodReference getter &&
                        getter.Name == "get_All" && getter.DeclaringType.FullName.StartsWith("Basic.Reference.Assemblies.Net", StringComparison.Ordinal),
                    op => op.MatchCall(typeof(Enumerable), nameof(Enumerable.Concat))))
                throw new NotSupportedException("Unrecognized tModLoader framework reference list.");

            cursor.RemoveRange(2);
            cursor.Index = 0;
            cursor.Emit(OpCodes.Ldarg_1);
            cursor.EmitDelegate<Action<List<string>>>(references =>
            {
                references.RemoveAll(path => names.Contains(Path.GetFileName(path)));
                references.AddRange(framework);
            });
        });
    }
}
