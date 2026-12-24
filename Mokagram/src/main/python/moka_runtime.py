import ast
import asyncio
import hashlib
import inspect
import json
import re
from base_plugin import BasePlugin


# Only these verified versions of desktop send hooks can transform a supplied draft.
# No automatic outgoing hooks, chat history or send API.
DESKTOP = {
    "quick_phrases": [
        "b18ad55a549decc59deb67786c417c2c91fc1d70ae23bd77b524524258936e72",
        [
            "phrase"
        ]
    ],
    "random_picker": [
        "105d8e708da9f767eb4048dae76ad7d483fe0e6025965be8317b52639bb82b49",
        [
            "roll",
            "pick"
        ]
    ],
    "text_tools": [
        "379b4de10e5e8615761ee351fd5423583b8a25a5fa04a923cee395a6bdd98e99",
        [
            "up",
            "low",
            "rev",
            "mock"
        ]
    ]
}


def manifest(tree, source):
    fields = {}
    commands = []
    for stmt in tree.body:
        if isinstance(stmt, ast.Assign) and isinstance(stmt.targets[0], ast.Name):
            key = stmt.targets[0].id
            if key in ("__id__", "__name__", "__version__", "__author__", "__permissions__"):
                fields[key] = ast.literal_eval(stmt.value)
        if isinstance(stmt, ast.ClassDef):
            for fn in stmt.body:
                if not isinstance(fn, (ast.FunctionDef, ast.AsyncFunctionDef)):
                    continue
                for dec in fn.decorator_list:
                    if not isinstance(dec, ast.Call) or getattr(dec.func, "id", None) != "command":
                        continue
                    args = {k.arg: ast.literal_eval(k.value) for k in dec.keywords}
                    name = ast.literal_eval(dec.args[0]) if dec.args else args.get("name", fn.name)
                    aliases = ast.literal_eval(dec.args[2]) if len(dec.args) > 2 else args.get("aliases", ())
                    for cmd in (name, *aliases):
                        if not re.fullmatch(r"[a-zA-Z0-9_]{1,32}", cmd) or cmd in commands:
                            raise ValueError("invalid command")
                        commands.append(cmd)
    pid = fields.get("__id__", "")
    hook = pid in DESKTOP
    if hook:
        digest, commands = DESKTOP[pid]
        if hashlib.sha256(source.encode("utf-8")).hexdigest() != digest:
            raise ValueError("unapproved desktop source")
    if not re.fullmatch(r"[a-zA-Z0-9_-]{1,48}", pid) or not commands or (fields.get("__permissions__") and not hook):
        raise ValueError("unsupported plugin")
    return dict(id=pid, title=str(fields.get("__name__", pid))[:64],
                version=str(fields.get("__version__", "1"))[:20], commands=commands)


class Context:
    def __init__(self, name, args):
        self.command, self.args = name, args
        self.text = "." + name + " " + args
        self.result = ""

    def reply(self, text, **kwargs):
        self.result = str(text)

    answer = reply
    edit = reply


def dispatch(source, cmd, arg, locale, settings):
    tree = ast.parse(source, filename="<moka plugin>")
    info = manifest(tree, source)
    if not cmd:
        return json.dumps(info)
    if cmd not in info["commands"]:
        raise ValueError("unknown command")
    namespace = {"__name__": info["id"]}
    exec(compile(tree, "<moka plugin>", "exec"), namespace)
    for cls in namespace.values():
        if not isinstance(cls, type) or cls is BasePlugin or not issubclass(cls, BasePlugin):
            continue
        if info["id"] in DESKTOP and "send_message_hook" in vars(cls):
            from mokagram_sdk.base_plugin import HookStrategy
            text = arg if cmd == "phrase" else "." + cmd + " " + arg
            response = cls().send_message_hook({"text": text})
            result = response.params["text"] if response.strategy == HookStrategy.MODIFY else ""
            return json.dumps(dict(result=result[:4096], settings=settings))
        for method in vars(cls).values():
            meta = getattr(method, "_moka_cmd", None)
            if meta is None or cmd not in (meta[0], *meta[2]):
                continue
            plugin = cls()
            plugin._ctx = ctx = Context(cmd, arg)
            plugin._settings = json.loads(settings)
            plugin._locale = locale
            result = method(plugin, ctx)
            if inspect.isawaitable(result):
                result = asyncio.run(result)
            data = json.dumps(plugin._settings, ensure_ascii=False, allow_nan=False)
            if len(data) > 16384:
                raise ValueError("settings too large")
            return json.dumps(dict(result=(ctx.result or str(result or ""))[:4096], settings=data))
    raise ValueError("missing handler")
