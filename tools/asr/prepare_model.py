"""يحوّل نموذج Tarteel (صيغة Hugging Face) إلى صيغة openai-whisper ليصدّره سكربت sherpa-onnx."""
import dataclasses
import re
import sys

import torch
from transformers import WhisperForConditionalGeneration
from whisper.model import ModelDimensions, Whisper

repo, output = sys.argv[1], sys.argv[2]
hf = WhisperForConditionalGeneration.from_pretrained(repo)
c = hf.config
dims = ModelDimensions(
    n_mels=c.num_mel_bins, n_audio_ctx=c.max_source_positions, n_audio_state=c.d_model,
    n_audio_head=c.encoder_attention_heads, n_audio_layer=c.encoder_layers,
    n_vocab=c.vocab_size, n_text_ctx=c.max_target_positions, n_text_state=c.d_model,
    n_text_head=c.decoder_attention_heads, n_text_layer=c.decoder_layers,
)

RULES = [
    (r"^model\.", ""), (r"\.layers\.", ".blocks."),
    (r"\.encoder_attn_layer_norm\.", ".cross_attn_ln."), (r"\.encoder_attn\.", ".cross_attn."),
    (r"\.self_attn_layer_norm\.", ".attn_ln."), (r"\.self_attn\.", ".attn."),
    (r"\.q_proj\.", ".query."), (r"\.k_proj\.", ".key."), (r"\.v_proj\.", ".value."), (r"\.out_proj\.", ".out."),
    (r"\.fc1\.", ".mlp.0."), (r"\.fc2\.", ".mlp.2."), (r"\.final_layer_norm\.", ".mlp_ln."),
    (r"^encoder\.embed_positions\.weight", "encoder.positional_embedding"),
    (r"^decoder\.embed_positions\.weight", "decoder.positional_embedding"),
    (r"^decoder\.embed_tokens\.", "decoder.token_embedding."),
    (r"^encoder\.layer_norm\.", "encoder.ln_post."), (r"^decoder\.layer_norm\.", "decoder.ln."),
]

state = {}
for key, value in hf.state_dict().items():
    if key.startswith("proj_out"):
        continue
    for pattern, replacement in RULES:
        key = re.sub(pattern, replacement, key)
    state[key] = value

# نتأكد أن كل وزن وصل إلى مكانه
missing, unexpected = Whisper(dims).load_state_dict(state, strict=False)
assert not unexpected, unexpected
assert all(k == "alignment_heads" for k in missing), missing
torch.save({"dims": dataclasses.asdict(dims), "model_state_dict": state}, output)
print(dims)
