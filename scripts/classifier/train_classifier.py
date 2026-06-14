import os
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.linear_model import LogisticRegression
from sklearn.pipeline import Pipeline
from skl2onnx import convert_sklearn
from skl2onnx.common.data_types import StringTensorType

# Label 0: On-Device Friendly (greetings, simple questions, short commands, chit-chat)
# Label 1: Complex (coding questions, translations, long summaries, deep reasoning)
data = [
    # --- On-device friendly (Label 0) ---
    ("hello", 0),
    ("hi there", 0),
    ("good morning", 0),
    ("how are you today?", 0),
    ("who are you?", 0),
    ("what is your name?", 0),
    ("tell me a short joke", 0),
    ("say hello in Spanish", 0),
    ("what time is it?", 0),
    ("what is the capital of France?", 0),
    ("how to say thank you in French", 0),
    ("what is 2 + 2?", 0),
    ("what is the weather like today?", 0),
    ("thank you so much", 0),
    ("bye bye", 0),
    ("nice to meet you", 0),
    ("please help me", 0),
    ("greetings", 0),
    # --- Complex (Label 1) ---
    ("write a hello world in Kotlin", 1),
    ("explain quantum physics in simple terms", 1),
    ("solve 4832 * 2381", 1),
    ("translate this text to Japanese: Hello, how are you today?", 1),
    ("write a python script to parse JSON", 1),
    ("give me a detailed recipe for lasagna", 1),
    ("how do i implement binary search in Rust?", 1),
    ("summarize this research paper: [insert long text]", 1),
    ("write a cover letter for a software engineer role", 1),
    ("can you write a complex SQL query to join three tables?", 1),
    ("explain the difference between REST and GraphQL", 1),
    ("write an essay about climate change", 1),
    ("how to set up a docker container for postgresql", 1),
    ("debug this java code: public static void main...", 1),
    ("generate a mock dataset of users in JSON", 1),
    ("what is the time complexity of quicksort?", 1),
]

texts = [item[0] for item in data]
labels = [item[1] for item in data]

# Create pipeline: TfidfVectorizer + LogisticRegression
# We configure separators to ensure the ONNX runtime splits words correctly without regex engines
pipeline = Pipeline(
    [
        ("tfidf", TfidfVectorizer(token_pattern=r"(?u)\b\w+\b")),
        ("clf", LogisticRegression()),
    ]
)

pipeline.fit(texts, labels)

# Convert to ONNX format
initial_type = [("input", StringTensorType([None, 1]))]

# Specify the separators option to ensure the ONNX vectorizer handles tokenization correctly
options = {
    TfidfVectorizer: {
        "separators": [" ", ".", ",", "!", "?", "\n", "\t", "\r", ";", ":", "-", "_"]
    }
}

onnx_model = convert_sklearn(pipeline, initial_types=initial_type, options=options)

# Output path to shared/src/androidMain/assets/classifier.onnx
shared_assets_dir = os.path.abspath(
    os.path.join(
        os.path.dirname(__file__), "../../apps/gemmai/shared/src/androidMain/assets"
    )
)
os.makedirs(shared_assets_dir, exist_ok=True)
output_path = os.path.join(shared_assets_dir, "classifier.onnx")

with open(output_path, "wb") as f:
    f.write(onnx_model.SerializeToString())

print(f"Model successfully trained and saved to: {output_path}")
