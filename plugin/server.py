"""Private local MCP prototype. Do not expose unauthenticated on the internet."""
from mcp.server.fastmcp import FastMCP
from mcp.types import ToolAnnotations
from mixpatch import make_patch, parse_patch, LIMITS
mcp=FastMCP("AutoTune Studio Assistant",host="127.0.0.1",port=8765)
@mcp.tool(annotations=ToolAnnotations(readOnlyHint=True,openWorldHint=False))
def vocal_parameter_ranges()->dict:
    """List supported real vocal engine controls and their integer ranges."""
    return {"ranges":LIMITS,"target":"live_vocal","notes":"Does not read or control phone. Formant values are tenths of semitones."}
@mcp.tool(annotations=ToolAnnotations(readOnlyHint=True,openWorldHint=False))
def inspect_vocal_settings(exported_json:str)->dict:
    """Validate settings exported manually by AutoTune Studio. No audio analysis."""
    return parse_patch(exported_json)
@mcp.tool(annotations=ToolAnnotations(readOnlyHint=True,openWorldHint=False))
def propose_vocal_mix(settings:dict[str,int])->dict:
    """Create a JSON mixpatch proposal for manual review/import on Android. Does not apply it."""
    return make_patch(settings)
if __name__=="__main__":
    mcp.run(transport="streamable-http")
