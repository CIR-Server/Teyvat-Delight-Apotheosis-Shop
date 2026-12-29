"""Offline checks. Only javap reads mod jars. The isolated simulation uses Gson and test doubles."""
import argparse
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile
import tomllib
import zipfile

parser = argparse.ArgumentParser()
parser.add_argument("--mods", type=Path, required=True)
parser.add_argument("--jdk", type=Path, required=True)
parser.add_argument("--gson", type=Path, required=True)
parser.add_argument("--kubejs", type=Path, help="Optional local gem overrides")
args = parser.parse_args()
app = Path(__file__).resolve().parents[1]
code = app / "src/main/java/cir/dailyshop"
def jdk(tool):
    return args.jdk / "bin" / (tool+".exe" if os.name=="nt" else tool)
def read(p):
    return p.read_text(encoding="utf-8-sig")
def dump(p, data):
    p.write_text(json.dumps(data), encoding="utf-8")
def mod(mask):
    files = list(args.mods.glob(mask))
    assert len(files)==1, mask
    return files[0]

# Missing optional targets only produce log messages, so a successful world load is insufficient.
resources = app / "src/main/resources"
configs = tomllib.loads(read(resources / "META-INF/neoforge.mods.toml"))["mixins"]
for hook in ("TwilightFrostMixin", "TwilightArmorMixin"):
    owners = [cfg for cfg in configs if hook in json.loads(read(resources / cfg["config"]))["mixins"]]
    assert len(owners) == 1 and owners[0].get("requiredMods") == ["twilightforest"], hook

# NeoForge 21.1 evaluates data map conditions per entry, not at the root.
chain = "twilightforest:block_and_chain"
mapping = json.loads(read(resources / "data/apotheosis/data_maps/item/loot_category_overrides.json"))["values"][chain]
conditions = mapping["neoforge:conditions"]
assert {"type": "neoforge:mod_loaded", "modid": "twilightforest"} in conditions
assert {"type": "neoforge:item_exists", "item": chain} in conditions
assert {"type": "neoforge:not", "value": {"type": "neoforge:mod_loaded", "modid": "apothic_category_compat"}} in conditions
assert mapping["neoforge:value"] == "apotheosis:bow"

create = mod("*create-1.21.1-6.0.10.jar")
teyvat = mod("*teyvatdelight-1.2.1.jar")
apoth = mod("*Apotheosis-1.21.1-8.9.0.jar")
prefix = "com.simibubi.create.content.logistics."
attr = prefix+"item.filter.attribute.attributes.InTagAttribute"
def javap(artifact, *classes):
    output = subprocess.check_output([jdk("javap"), "-J-Dfile.encoding=UTF-8", "-p", "-c",
                                     "-classpath", artifact, *classes])
    return output.decode("utf-8", "replace")
create_code = javap(create, attr, attr+"$Type", prefix+"item.filter.attribute.ItemAttribute",
                    prefix+"filter.AttributeFilterScreen", prefix+"filter.FilterItemStack$AttributeFilterItemStack")
for marker in ["ItemStack.getTags:()", "TagKey.codec:", "ItemStack.is:(Lnet/minecraft/tags/TagKey;)Z",
               "ItemAttribute.saveStatic:", "CatnipCodecUtils.encode:", "CatnipCodecUtils.decodeOrNull:",
               "ItemAttributeType.getAllAttributes:", "ItemAttribute.appliesTo:", "ItemAttributeEntry.inverted:"]:
    assert marker in create_code, marker
package = "com.guoche.teyvatdelight.entity.katheryne."
book = javap(teyvat,package+"ShopBook",package+"KatheryneContentFormat")
products = book.split(" products(net.minecraft.server.level.ServerPlayer,")[1].split(" gachaPreview(")[0]
draw = "CommissionConfig.drawChoices:(Lnet/minecraft/server/level/ServerPlayer;Ljava/util/List;IZ)Ljava/util/List;"
assert products.count(draw)==1
assert re.search(r'Stream.toList:\(\)Ljava/util/List;\s+\d+: putfield .*ShopBook\$Entry.rolled:',products.split(draw)[1])
assert "checked:(Ljava/lang/String;Ljava/util/Map$Entry;" in book
print("Create 6.0.10 and Teyvat Delight 1.2.1 call sites found")

def flatten(path):
    # Run the actual method bodies with local stand-ins, without booting the game.
    s = re.sub(r'(?m)^(?:import |package | *@(?:Mod|Mixin|ModifyReturnValue)\().*$','',read(path))
    s = s.replace('public final class','final class').replace('public abstract class','abstract class')
    return re.sub('private (static )?([^\\n]+ cir\\$)',r'\1\2',s).replace('private static final Logger LOG','private static final FakeLog LOG')

with tempfile.TemporaryDirectory() as td:
    tmp = Path(td)
    with zipfile.ZipFile(apoth) as z:
        types = {}
        for name in sorted(z.namelist()):
            if not re.fullmatch(r"data/apotheosis/gems/.+\.json",name):
                continue
            local = args.kubejs / name if args.kubejs else None
            spec = json.loads(read(local) if local and local.is_file() else z.read(name))
            types["apotheosis:"+name.removeprefix("data/apotheosis/gems/").removesuffix(".json")] = [
                spec.get("min_purity","cracked").upper(),spec.get("constraints",{}).get("dimensions",[""])[0]]
        dump(tmp/"gems.json",types)
    with zipfile.ZipFile(teyvat) as z:
        stock = json.loads(z.read("data/teyvatdelight/katheryne/shops/daily_shop.json"))
        dump(tmp/"regular.json",json.loads(z.read("data/teyvatdelight/katheryne/shops/shop.json")))
    dump(tmp/"stock.json",stock)
    stock["offers"][:3] = json.loads(read(app/"tests/cir-offers.json"))
    dump(tmp/"configured.json",stock)
    files = [code / f for f in ("DailyShop.java", "GemCatalog.java", "GemPurityTags.java", "ShopDefaults.java",
                               "TraderOffers.java", "mixin/GemIngredientMixin.java", "mixin/GemStackMixin.java")]
    java = read(app/"tests/Harness.java.in")+"\n"+"\n".join(flatten(p) for p in files)
    (tmp/"Harness.java").write_text(java,encoding="utf-8")
    subprocess.run([jdk("javac"), "-proc:none", "-encoding","UTF-8","--release","21","-classpath",
                    args.gson,"-d",tmp,tmp/"Harness.java"],check=True)
    subprocess.run([jdk("java"),"-ea","-cp",str(tmp)+os.pathsep+str(args.gson),"Harness",
                    tmp/"gems.json",app/"gem-tags.json",tmp/"stock.json",tmp/"configured.json",tmp/"regular.json"],check=True)
