# Third-Party Notices

## Face embedding model (app/src/main/assets/mobilefacenet.tflite)

Derived from the pretrained checkpoint `arch/pretrained_model/MobileFaceNet_9925_9680.pb`
published in [sirius-ai/MobileFaceNet_TF](https://github.com/sirius-ai/MobileFaceNet_TF),
licensed under the Apache License, Version 2.0
(https://www.apache.org/licenses/LICENSE-2.0).

**Change made**: the original TensorFlow frozen graph (`.pb`) was converted to TensorFlow
Lite format (`.tflite`, float16) using `tf.compat.v1.lite.TFLiteConverter.from_frozen_graph`.
No changes were made to the model's weights or architecture; the conversion was verified to
reproduce the original graph's output (cosine similarity ~1.0 on a random-input check).

A copy of the Apache License, Version 2.0 is available at
https://www.apache.org/licenses/LICENSE-2.0.
