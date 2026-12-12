"""Compare fixed windows of the same in-game scene. Requires Pillow and NumPy."""
import sys
from pathlib import Path
from PIL import Image
import numpy as np

# Coordinates on the 1300 x 784 reference viewport. Origin is the top left.
windows={
    'inner water':(512,418,640,460),
    'outer water':(935,418,1063,460),
    'inner flame':(380,325,487,397),
    'outer flame':(1130,305,1268,398),
    'smoke and sky':(356,159,499,311),
    'first person':(665,516,954,708),
}
def read(path,shot):
    with Image.open(path/(shot+'.png')) as im:
        return np.asarray(im.convert('RGB')).astype(np.int16)
def compare(path,first,second,names):
    a=read(path,first)
    b=read(path,second)
    assert a.shape==b.shape
    h,w=a.shape[:2]
    result={}
    for name in names:
        x,y,X,Y=windows[name]
        crop=np.s_[int(y*h/784):int(Y*h/784),int(x*w/1300):int(X*w/1300)]
        d=np.abs(a[crop]-b[crop])
        result[name]=round(float((d.max(axis=2)>2).mean())*100,3)
    return result
def report(path):
    names=list(windows)
    return {key:compare(path,'hold1',key,names[:5]) for key in ('hold2','moved','again')} | {
        key:compare(path,key+'1',key+'2',names[5:]) for key in ('wear','fire')}
if __name__=='__main__':
    for folder in sys.argv[1:]:
        print(folder)
        for shot,diff in report(Path(folder)).items():print(shot,diff)
