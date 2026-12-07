from PIL import Image
import numpy as np

im = Image.open(r"C:\Users\Dio\.gemini\antigravity-cli\brain\8177bc47-4a30-467e-b379-e19c0df938bb\s_gameplay.png")
arr = np.array(im)

print("Image shape:", arr.shape)
# Sample Link's head/face (around center X=1200, Y=380)
face_region = arr[360:400, 1180:1220]
print("Face region min RGB:", face_region[:,:,:3].min(axis=(0,1)), "max RGB:", face_region[:,:,:3].max(axis=(0,1)), "mean RGB:", face_region[:,:,:3].mean(axis=(0,1)))

# Sample Link's tunic (around center X=1200, Y=560)
tunic_region = arr[540:580, 1180:1220]
print("Tunic region min RGB:", tunic_region[:,:,:3].min(axis=(0,1)), "max RGB:", tunic_region[:,:,:3].max(axis=(0,1)), "mean RGB:", tunic_region[:,:,:3].mean(axis=(0,1)))

# Sample floor (around center X=1200, Y=800)
floor_region = arr[780:820, 1180:1220]
print("Floor region min RGB:", floor_region[:,:,:3].min(axis=(0,1)), "max RGB:", floor_region[:,:,:3].max(axis=(0,1)), "mean RGB:", floor_region[:,:,:3].mean(axis=(0,1)))

# Sample UI Heart (around X=370, Y=65)
heart_region = arr[50:80, 350:390]
print("Heart region min RGB:", heart_region[:,:,:3].min(axis=(0,1)), "max RGB:", heart_region[:,:,:3].max(axis=(0,1)), "mean RGB:", heart_region[:,:,:3].mean(axis=(0,1)))

# Let's check if the ratio of R:G:B in Link's face is skin-tone
mean_face = face_region[:,:,:3].mean(axis=(0,1))
print("Face normalized:", mean_face / (mean_face.max() or 1))

mean_tunic = tunic_region[:,:,:3].mean(axis=(0,1))
print("Tunic normalized:", mean_tunic / (mean_tunic.max() or 1))
