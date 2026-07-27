import fs from 'node:fs/promises';
import { FileBlob, PresentationFile } from '@oai/artifact-tool';

const input = '/Users/luu/Developer/projects/reputation-risk-platform/.tmp-ppt-edit-06/template-starter.pptx';
const output = '/Users/luu/Playground/IMAGE/editable_deck/舆情智能巡航_可编辑_第6页已修改.pptx';
const work = '/Users/luu/Developer/projects/reputation-risk-platform/.tmp-ppt-edit-06';

async function writeBlob(path, blob) {
  await fs.writeFile(path, new Uint8Array(await blob.arrayBuffer()));
}

const presentation = await PresentationFile.importPptx(await FileBlob.load(input));
const slide = presentation.resolve('sl/x8f69ofe');

const reviseText = (id, position, fontSize, alignment = 'center') => {
  const shape = presentation.resolve(id);
  shape.position = position;
  shape.text.style = {
    fontSize,
    alignment,
    verticalAlignment: 'middle',
    typeface: 'PingFang SC',
  };
};

// Make the three section captions readable without changing their wording.
reviseText('sh/gju58ji9', { left: 40, top: 116, width: 142, height: 55 }, 16, 'left');
reviseText('sh/jet8nm1c', { left: 40, top: 221, width: 142, height: 60 }, 15.5, 'left');
reviseText('sh/50bqpcj2', { left: 40, top: 358, width: 142, height: 38 }, 16, 'left');

// Centre all process labels within their pre-existing cards and prevent accidental wraps.
const labels = [
  ['sh/4f2pgr2h', { left: 236, top: 133, width: 82, height: 28 }, 14],
  ['sh/va98j210', { left: 370, top: 133, width: 129, height: 28 }, 13.5],
  ['sh/u907axkf', { left: 555, top: 101, width: 79, height: 26 }, 13],
  ['sh/hcrqlcj6', { left: 641, top: 101, width: 79, height: 26 }, 13],
  ['sh/wbipc72l', { left: 727, top: 101, width: 79, height: 26 }, 12.5],
  ['sh/7698f214', { left: 813, top: 101, width: 79, height: 26 }, 12.5],
  ['sh/m5076xkj', { left: 555, top: 141, width: 79, height: 26 }, 12.5],
  ['sh/2dkbalg3', { left: 641, top: 141, width: 79, height: 26 }, 12.5],
  ['sh/netcjqxo', { left: 727, top: 141, width: 79, height: 26 }, 13],
  ['sh/of2tcvy9', { left: 813, top: 141, width: 79, height: 26 }, 12.5],
  ['sh/pgbul0fu', { left: 278, top: 237, width: 70, height: 28 }, 13.5],
  ['sh/ep0b6lg7', { left: 475, top: 201, width: 118, height: 26 }, 13.5],
  ['sh/fq9cfqxc', { left: 475, top: 237, width: 118, height: 26 }, 13.5],
  ['sh/0r2t8vyx', { left: 475, top: 273, width: 118, height: 26 }, 13.5],
  ['sh/1sbuh0fi', { left: 755, top: 237, width: 114, height: 28 }, 13],
  ['sh/ql0b21gv', { left: 267, top: 349, width: 90, height: 54 }, 12.5],
  ['sh/rm9sb6xg', { left: 445, top: 336, width: 145, height: 27 }, 12.5],
  ['sh/9gfeh4zy', { left: 445, top: 375, width: 150, height: 27 }, 12],
  ['sh/8f6x8jid', { left: 666, top: 363, width: 68, height: 28 }, 12.5],
  ['sh/7exwfehs', { left: 805, top: 363, width: 100, height: 28 }, 12.5],
  ['sh/mdof6907', { left: 110, top: 448, width: 145, height: 30 }, 13.5],
  ['sh/lcfed4z2', { left: 345, top: 448, width: 165, height: 30 }, 12.5],
  ['sh/kb6d4zih', { left: 594, top: 448, width: 145, height: 30 }, 13.5],
  ['sh/zaxwbuhw', { left: 824, top: 448, width: 120, height: 30 }, 13.5],
];
for (const [id, position, size] of labels) reviseText(id, position, size);

const red = '#B00B12';
const addArrow = (name, left, top, width = 20, height = 18) => {
  slide.shapes.add({
    geometry: 'rightArrow',
    name,
    position: { left, top, width, height },
    fill: red,
    line: { style: 'solid', fill: red, width: 0 },
  });
};

// Directional flow arrows placed only in the existing white gaps between cards.
addArrow('flow-1-post-to-analysis', 337, 124, 20, 18);
addArrow('flow-1-analysis-to-tags', 515, 124, 20, 18);
addArrow('flow-2-event-to-agents', 370, 240, 20, 18);
addArrow('flow-2-agents-to-advice', 675, 240, 20, 18);
addArrow('flow-3-case-to-search', 365, 366, 18, 16);
addArrow('flow-3-search-to-sort', 602, 366, 14, 16);
addArrow('flow-3-sort-to-advice', 745, 366, 18, 16);

await writeBlob(`${work}/slide-06-before.png`, await presentation.export({ slide, format: 'png', scale: 2 }));
await fs.writeFile(`${work}/slide-06-after.layout.json`, await (await slide.export({ format: 'layout' })).text());
await writeBlob(`${work}/deck-after.webp`, await presentation.export({ format: 'webp', montage: true, scale: 1 }));

const pptx = await PresentationFile.exportPptx(presentation);
await pptx.save(output);

const verification = await presentation.inspect({ kind: 'slide,textbox,shape', maxChars: 12000 });
await fs.writeFile(`${work}/final-inspect.ndjson`, verification.ndjson);
console.log(output);
