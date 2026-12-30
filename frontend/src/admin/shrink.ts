/** Phone photos are several MB. This makes them at most 1600 pixels wide, so the store stays quick and small. */
export async function shrink(file: File): Promise<File> {
  const image = await createImageBitmap(file).catch(() => { throw new Error(`${file.name} is not a photo we can read. Use JPG, PNG or WebP.`); });
  const scale = Math.min(1, 1600 / Math.max(image.width, image.height));
  const canvas = document.createElement("canvas");
  canvas.width = Math.round(image.width * scale);
  canvas.height = Math.round(image.height * scale);
  const ctx = canvas.getContext("2d")!;
  ctx.fillStyle = "#fff";
  ctx.fillRect(0, 0, canvas.width, canvas.height);
  ctx.drawImage(image, 0, 0, canvas.width, canvas.height);
  const blob = await new Promise<Blob | null>((r) => canvas.toBlob(r, "image/jpeg", 0.85));
  return blob ? new File([blob], "photo.jpg", { type: "image/jpeg" }) : file;
}
