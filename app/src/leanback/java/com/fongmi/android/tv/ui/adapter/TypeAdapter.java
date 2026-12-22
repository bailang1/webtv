package com.fongmi.android.tv.ui.adapter;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.fongmi.android.tv.R;
import com.fongmi.android.tv.bean.Class;
import com.fongmi.android.tv.databinding.AdapterTypeBinding;
import com.fongmi.android.tv.databinding.AdapterTypeChipBinding;
import com.fongmi.android.tv.utils.ImgUtil;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TypeAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private final OnClickListener mListener;
    private final List<Class> mItems;
    private final Map<String, List<String>> mCovers = new HashMap<>();
    private final boolean mTextOnly;

    public TypeAdapter(OnClickListener listener) {
        this(listener, false);
    }

    /** textOnly=true: 只有名字的玻璃 pill（分类页顶部那排用，没有封面数据）。 */
    public TypeAdapter(OnClickListener listener, boolean textOnly) {
        mListener = listener;
        mItems = new ArrayList<>();
        mTextOnly = textOnly;
    }

    public void addAll(List<Class> items) {
        mItems.clear();
        mItems.addAll(items);
        mCovers.clear();
        notifyDataSetChanged();
    }

    public void putCovers(String typeId, List<String> covers) {
        mCovers.put(typeId, covers);
        notifyDataSetChanged();
    }

    public Class get(int position) {
        return mItems.get(position);
    }

    public int indexOf(Class item) {
        return mItems.indexOf(item);
    }

    @Override
    public int getItemCount() {
        return mItems.size();
    }

    @Override
    public int getItemViewType(int position) {
        return mTextOnly ? 1 : 0;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        if (viewType == 1) return new ChipHolder(AdapterTypeChipBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        return new ViewHolder(AdapterTypeBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        if (holder instanceof ChipHolder) {
            bindChip((ChipHolder) holder, position);
            return;
        }
        bindTile((ViewHolder) holder, position);
    }

    private void bindChip(ChipHolder holder, int position) {
        Class item = mItems.get(position);
        android.widget.TextView text = holder.binding.text;
        text.setText(item.getTypeName());
        text.setSelected(item.isSelected());
        text.setNextFocusUpId(R.id.title);
        text.setNextFocusDownId(R.id.recycler);
        text.setOnClickListener(v -> mListener.onItemClick(item));
        text.setOnFocusChangeListener((v, focused) -> text.setSelected(focused || item.isSelected()));
    }

    private void bindTile(ViewHolder holder, int position) {
        Class item = mItems.get(position);
        holder.binding.name.setText(item.getTypeName());
        holder.binding.getRoot().setSelected(item.isSelected());
        holder.binding.getRoot().setNextFocusUpId(R.id.title);
        holder.binding.getRoot().setNextFocusDownId(R.id.recycler);
        holder.binding.getRoot().setOnClickListener(v -> mListener.onItemClick(item));
        ImageView[] views = { holder.binding.cover0, holder.binding.cover1, holder.binding.cover2,
                holder.binding.reflect0, holder.binding.reflect1, holder.binding.reflect2 };
        List<String> covers = mCovers.get(item.getTypeId());
        for (int i = 0; i < views.length; i++) {
            String url = covers != null && i % 3 < covers.size() ? covers.get(i % 3) : null;
            if (url != null && !url.isEmpty()) {
                ImgUtil.load(item.getTypeName(), url, views[i]);
            } else {
                Glide.with(views[i]).clear(views[i]);
                views[i].setImageDrawable(null);
            }
        }
    }

    public interface OnClickListener {

        void onItemClick(Class item);

        void onRefresh(Class item);
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {

        private final AdapterTypeBinding binding;

        ViewHolder(@NonNull AdapterTypeBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }

    public static class ChipHolder extends RecyclerView.ViewHolder {

        private final AdapterTypeChipBinding binding;

        ChipHolder(@NonNull AdapterTypeChipBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
